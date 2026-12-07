#!/usr/bin/env bash
# Prepara um Ubuntu (22.04/24.04) para hospedar o PROJECT_ERP só com o Java (sem Node):
#   Java 21, PostgreSQL 18 (o mesmo do Windows: o dump entra sem conversão), curl, fuso de São Paulo,
#   usuário de serviço "projecterp", pasta /opt/projecterp, banco e senha do banco gerada aqui (nunca sai do servidor),
#   serviço systemd projecterp-api e o firewall (SSH e a porta da API).
# Pode rodar de novo: o que já existe fica como está. Uso:  sudo bash instalar.sh
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }

APP=/opt/projecterp
PORTA=${PORTA:-3000}
DB=${DB:-project_erp}

echo "== pacotes"
export DEBIAN_FRONTEND=noninteractive
apt-get update -q
apt-get install -y -q ca-certificates curl gnupg openjdk-25-jre-headless postgresql-common ufw
# PostgreSQL 18: o do Ubuntu quando ele já traz (26.04); senão o do repositório oficial (o 22.04/24.04 trazem versões
# mais antigas, que não leem o dump do 18)
apt-cache show postgresql-18 >/dev/null 2>&1 || /usr/share/postgresql-common/pgdg/apt.postgresql.org.sh -y
apt-get install -y -q postgresql-18 postgresql-client-18

echo "== fuso (as datas do ponto são no horário de Brasília) e idioma"
timedatectl set-timezone America/Sao_Paulo
# mensagens do banco em português, como no Windows (a API repassa algumas ao usuário); a tradução do PostgreSQL
# (postgres-18.mo) o migrar-banco.ps1 traz do Windows: o pacote do Ubuntu vem sem ela
locale -a | grep -qi '^pt_BR.utf8' || locale-gen pt_BR.UTF-8 >/dev/null

echo "== usuário e pasta"
id projecterp >/dev/null 2>&1 || useradd --system --home "$APP" --shell /usr/sbin/nologin projecterp
mkdir -p "$APP"
chown projecterp:projecterp "$APP"

echo "== banco"
if [ ! -f "$APP/.env" ]; then
    SENHA=$(openssl rand -base64 30 | tr -d '/+=' | cut -c1-32)
    sudo -u postgres psql -v ON_ERROR_STOP=1 -q <<SQL
DO \$\$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'projecterp') THEN CREATE ROLE projecterp LOGIN; END IF;
END \$\$;
ALTER ROLE projecterp WITH LOGIN PASSWORD '$SENHA';
-- importação do Saturno (psql com PGOPTIONS session_replication_role=replica)
GRANT SET ON PARAMETER session_replication_role TO projecterp;
SQL
    sudo -u postgres psql -tAc "SELECT 1 FROM pg_database WHERE datname = '$DB'" | grep -q 1 || sudo -u postgres createdb -O projecterp "$DB"
    sudo -u postgres psql -qc "ALTER DATABASE $DB SET lc_messages = 'pt_BR.UTF-8'"
    # pré-requisito do banco (catálogo, superusuário): conversão integer -> boolean das rotinas do Saturno
    sudo -u postgres psql -v ON_ERROR_STOP=1 -q -d "$DB" -f "$(dirname "$0")/../sql/prerequisito-banco.sql"
    umask 077
    cat > "$APP/.env" <<ENV
PORT=$PORTA
PAINEL_ENV=acme
CORS_ORIGINS=capacitor://localhost,http://localhost
PG_HOST=127.0.0.1
PG_PORT=5432
PG_USER=projecterp
PG_PASSWORD=$SENHA
PG_DB_MASTER=$DB
PG_SCHEMA_MASTER=project_erp_new
PG_DB_ACME=$DB
PG_SCHEMA_ACME=project_erp_new
PG_DB_EMPRESA2=$DB
PG_SCHEMA_EMPRESA2=project_erp_new
# senhas dos usuários com sal (PBKDF2): pode ligar aqui, este servidor só roda o Java novo
# segundo fator obrigatório para o master (no 1º login ele só consegue cadastrar o autenticador) - revisão de conformidade
MFA_MASTER=1
ENV
    chown projecterp:projecterp "$APP/.env"
    chmod 600 "$APP/.env"
    echo "   .env criado (senha do banco gerada, só neste arquivo)"
else
    echo "   .env já existe: mantido"
fi
# o banco só escuta na própria máquina
sed -i "s/^#\?listen_addresses.*/listen_addresses = 'localhost'/" /etc/postgresql/18/main/postgresql.conf
systemctl restart postgresql

echo "== serviço"
install -m 644 "$(dirname "$0")/projecterp-api.service" /etc/systemd/system/projecterp-api.service
systemctl daemon-reload
systemctl enable projecterp-api >/dev/null

echo "== backup diário e encerramento de cliente"
# só o root roda: backup.sh (pg_dump às 02:00, 14 dias) e encerrar-cliente.sh (cliente cancelou: zip + tira do ar)
# (fora de $APP: a pasta é do usuário do serviço, que poderia trocá-los e virar root)
install -o root -g root -m 700 "$(dirname "$0")/backup.sh" /usr/local/sbin/projecterp-backup.sh
install -o root -g root -m 700 "$(dirname "$0")/encerrar-cliente.sh" /usr/local/sbin/projecterp-encerrar-cliente.sh
cat > /etc/systemd/system/projecterp-backup.service <<'EOF'
[Unit]
Description=PROJECT_ERP - backup do banco
[Service]
Type=oneshot
ExecStart=/usr/local/sbin/projecterp-backup.sh
EOF
cat > /etc/systemd/system/projecterp-backup.timer <<'EOF'
[Unit]
Description=PROJECT_ERP - backup diário do banco
[Timer]
OnCalendar=*-*-* 02:00:00
Persistent=true
[Install]
WantedBy=timers.target
EOF
cat > /etc/systemd/system/projecterp-restauracao.service <<'EOF'
[Unit]
Description=PROJECT_ERP - teste de restauracao do backup (restaura numa base temporaria, confere e apaga)
After=postgresql.service
[Service]
Type=oneshot
ExecStart=/usr/local/sbin/projecterp-backup.sh testar
EOF
cat > /etc/systemd/system/projecterp-restauracao.timer <<'EOF'
[Unit]
Description=PROJECT_ERP - teste de restauracao mensal
[Timer]
OnCalendar=*-*-01 04:00
Persistent=true
[Install]
WantedBy=timers.target
EOF
systemctl daemon-reload
# backup cifrado (age): chave do servidor + chave de RECUPERAÇÃO em /root (o dono guarda fora e apaga)
/usr/local/sbin/projecterp-backup.sh preparar
systemctl enable --now projecterp-backup.timer projecterp-restauracao.timer >/dev/null

echo "== firewall"
# entra só o necessário (SSH interno, Tailscale); a API não fica aberta para a rede — o acesso é pelo link HTTPS.
# --teste: se o SSH cair, o firewall se desliga sozinho em 3 min (confirme com: systemctl stop ufw-desfaz.timer)
install -o root -g root -m 700 "$(dirname "$0")/firewall.sh" /usr/local/sbin/projecterp-firewall.sh
bash /usr/local/sbin/projecterp-firewall.sh --teste

echo
echo "Pronto. Falta: o banco (migrar-banco.ps1) e a aplicação (publicar.ps1), os dois rodados no Windows."
