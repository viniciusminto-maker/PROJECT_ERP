#!/usr/bin/env bash
# Simulação da migração SQL Server -> PostgreSQL no servidor, SEM tocar na produção (banco project_erp).
#
#   1) preparar  (o DONO roda uma vez, no terminal do servidor; pede a senha do "sa", que não fica gravada):
#        sudo projecterp-simulacao-sql.sh preparar
#      restaura /var/opt/mssql/backup/PROJECT_ERP_SIMULACAO.bak como o banco PROJECT_ERP_SIMULACAO no SQL Server e cria o
#      login "projecterp_migracao" SÓ DE LEITURA nesse banco (senha aleatória em /root/.projecterp-simulacao.env, só root lê).
#   2) migrar    (root):  sudo projecterp-simulacao-sql.sh migrar
#      recria o banco PostgreSQL "projecterp_simulacao" e roda a migração de /usr/local/share/projecterp-migracao:
#      tabelas + dados (02), rotinas (06) e conferência linha a linha (05).
#   3) remover   (root):  sudo projecterp-simulacao-sql.sh remover   (apaga só os dois bancos de simulação)
set -euo pipefail
SQLCMD=$(ls /opt/mssql-tools*/bin/sqlcmd | head -1)
BAK=/var/opt/mssql/backup/PROJECT_ERP_SIMULACAO.bak
MS_DB=PROJECT_ERP_SIMULACAO
PG_SIM=projecterp_simulacao
CRED=/root/.projecterp-simulacao.env
MIG=/usr/local/share/projecterp-migracao   # do root (fora de /opt/projecterp, que é do usuário do serviço)
TRAB=/var/lib/projecterp-simulacao
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }
[ "$PG_SIM" != project_erp ] || exit 9   # nunca a produção

sa() { SQLCMDPASSWORD="$SA" "$SQLCMD" -S localhost -U sa -C -b -h -1 -W -Q "SET NOCOUNT ON; $1"; }

case "${1:-}" in
preparar)
    [ -f "$BAK" ] || { echo "falta $BAK"; exit 1; }
    read -r -s -p "Senha do sa do SQL Server: " SA; echo
    sa "SELECT 'conectado: ' + @@SERVERNAME" || { echo "senha do sa recusada"; exit 1; }
    if [ "$(sa "SELECT count(*) FROM sys.databases WHERE name = '$MS_DB'")" != 0 ]; then
        echo "o banco $MS_DB já existe no SQL Server (não mexi nele)"
    else
        echo "== restaurando $MS_DB"
        sa "RESTORE DATABASE [$MS_DB] FROM DISK = N'$BAK' WITH MOVE 'HS_SATURNO' TO '/var/opt/mssql/data/$MS_DB.mdf',
            MOVE 'HS_SATURNO_LOG' TO '/var/opt/mssql/data/${MS_DB}_log.ldf', RECOVERY, STATS = 25"
    fi
    echo "== login de leitura projecterp_migracao"
    SENHA="$(openssl rand -base64 24 | tr -d '/+=')Aa1!"
    sa "IF SUSER_ID('projecterp_migracao') IS NULL CREATE LOGIN projecterp_migracao WITH PASSWORD = N'$SENHA', DEFAULT_DATABASE = [$MS_DB], CHECK_POLICY = ON;
        ELSE ALTER LOGIN projecterp_migracao WITH PASSWORD = N'$SENHA';
        USE [$MS_DB];
        IF USER_ID('projecterp_migracao') IS NULL CREATE USER projecterp_migracao FOR LOGIN projecterp_migracao;
        ALTER ROLE db_datareader ADD MEMBER projecterp_migracao; GRANT VIEW DEFINITION TO projecterp_migracao;"
    umask 077; printf 'MSSQL_USER=projecterp_migracao\nMSSQL_PASSWORD=%s\n' "$SENHA" > "$CRED"
    # o mesmo login de leitura para o conversor do painel (Bases > Nova base > Importar do Saturno): cifrado (POL-CRIPTO-001)
    CS=/etc/credstore.encrypted; DROP=/etc/systemd/system/projecterp-api.service.d/credenciais.conf
    install -d -m 700 "$CS"; install -d -m 755 "$(dirname "$DROP")"
    printf '%s' projecterp_migracao | systemd-creds encrypt --name=SATURNO_USER - "$CS/projecterp.SATURNO_USER" 2>/dev/null
    printf '%s' "$SENHA" | systemd-creds encrypt --name=SATURNO_PASSWORD - "$CS/projecterp.SATURNO_PASSWORD" 2>/dev/null
    chmod 600 "$CS"/projecterp.SATURNO_*
    [ -f "$DROP" ] || printf '[Service]\n' > "$DROP"
    for k in SATURNO_USER SATURNO_PASSWORD; do grep -q "^LoadCredentialEncrypted=$k:" "$DROP" || echo "LoadCredentialEncrypted=$k:$CS/projecterp.$k" >> "$DROP"; done
    systemctl daemon-reload; systemctl restart projecterp-api
    unset SA SENHA
    echo "Pronto: $MS_DB no SQL Server (login de leitura salvo em $CRED e, cifrado, para o painel)."
    echo "Teste no painel: Configurações > Bases > Nova base > Importar TUDO do Saturno, servidor localhost, banco $MS_DB."
    ;;
migrar)
    [ -f "$CRED" ] || { echo "rode antes: $0 preparar"; exit 1; }
    set -a; . "$CRED"; set +a
    export MSSQL_SERVER=localhost MSSQL_DB=$MS_DB MSSQL_DRIVER="ODBC Driver 18 for SQL Server" PG_DB=$PG_SIM PG_HOST= PSQL=psql
    pg() { sudo -u postgres psql -X -qAt -v ON_ERROR_STOP=1 "$@"; }
    echo "== banco PostgreSQL $PG_SIM (novo)"
    pg -d postgres -c "DROP DATABASE IF EXISTS $PG_SIM WITH (FORCE)" -c "CREATE DATABASE $PG_SIM"
    pg -d $PG_SIM -c "CREATE SCHEMA project_erp_new" -c "DROP SCHEMA IF EXISTS public" \
       -c "ALTER DATABASE $PG_SIM SET search_path = project_erp_new" \
       -c "CREATE COLLATION project_erp_new.ci_as (provider = icu, locale = 'und-u-ks-level2', deterministic = false)"
    # cópia de trabalho dos scripts (o psql roda como postgres, que grava os CSVs temporários aqui)
    rm -rf "$TRAB"; install -d -o postgres -g postgres -m 700 "$TRAB"
    cp -r "$MIG"/*.py "$MIG"/levels.json "$MIG"/pg "$TRAB"/; chown -R postgres:postgres "$TRAB"
    cd "$TRAB"
    run() { sudo -u postgres --preserve-env=MSSQL_USER,MSSQL_PASSWORD,MSSQL_SERVER,MSSQL_DB,MSSQL_DRIVER,PG_DB,PG_HOST,PSQL python3 "$@"; }
    t0=$(date +%s)
    echo "== 1/3 tabelas e dados";  run 02_migrate_schema_data.py
    echo "== 2/3 rotinas de cálculo"; run 06_aplicar_rotinas.py || echo "   (rotinas com erro acima)"
    echo "== 3/3 conferência linha a linha"; run 05_verify_data.py
    rm -rf "$TRAB/data"
    echo "Simulação concluída em $(( $(date +%s) - t0 )) s. Destino: banco $PG_SIM (a produção project_erp não foi tocada)."
    ;;
remover)
    [ -f "$CRED" ] || { echo "sem credenciais: nada a remover pelo login de leitura"; }
    sudo -u postgres psql -X -qc "DROP DATABASE IF EXISTS $PG_SIM WITH (FORCE)"
    echo "banco $PG_SIM removido. O $MS_DB do SQL Server só sai com o sa:"
    echo "  sqlcmd -S localhost -U sa -C -Q \"DROP DATABASE [$MS_DB]; DROP LOGIN projecterp_migracao\""
    ;;
*) sed -n '2,13p' "$0"; exit 1 ;;
esac
