#!/usr/bin/env bash
# Cliente cancelou o contrato: guarda o banco dele em ZIPs conferidos e tira a aplicação dele do ar.
# Retenção (INV-CLASS-001 / PGSI §5.6.14, decisão do dono em 20/10/2026): enquanto há contrato nada é descartado;
# os prazos contam do CANCELAMENTO. Por isso o encerramento gera 3 zips:
#   <base>_<quando>.zip            ponto, cadastros e o resto            sem descarte automático
#   <base>_<quando>_rosto.zip      rostos (faces) e leituras NR-1        apagado 5 anos depois (projecterp-retencao)
#   <base>_<quando>_gps.zip        local das batidas (loc_batidas_api)   apagado 2 anos depois (projecterp-retencao)
# Os prazos ficam em $DIR/retencao.tsv. O banco só sai do servidor com --remover-banco, e só depois dos zips conferidos.
#
#   sudo projecterp-encerrar-cliente.sh <base> [--remover-banco]          um cliente (base/tenant) cancela
#   sudo projecterp-encerrar-cliente.sh --servidor-todo [--remover-banco] o servidor inteiro sai (todos os clientes)
#
# O zip vai para /var/backups/projecterp/encerrados (só o root lê). Copie para fora do servidor e guarde pelo prazo legal.
# Restaurar: unzip ARQUIVO.zip && sudo -u postgres pg_restore --no-owner -d BANCO_NOVO ARQUIVO.dump  (veja o LEIA-ME.txt)
set -euo pipefail
APP=${APP:-/opt/projecterp}
DIR=${DIR:-/var/backups/projecterp/encerrados}
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }
[ $# -ge 1 ] || { sed -n '2,12p' "$0"; exit 1; }
ALVO=$1; REMOVER=0; CONFIRMO=${CONFIRMO:-}
for a in "${@:2}"; do case "$a" in --remover-banco) REMOVER=1;; *) echo "opção desconhecida: $a"; exit 1;; esac; done

envv() { [ -f "$APP/.env" ] && grep -E "^$1=" "$APP/.env" | tail -1 | cut -d= -f2- | tr -d "\"'" || true; }
MDB=$(envv PG_DB_MASTER); MDB=${MDB:-project_erp}
MS=$(envv PG_SCHEMA_MASTER); MS=${MS:-project_erp_new}
pg() { sudo -u postgres "$@"; }
psqlm() { pg psql -d "$MDB" -tAX -v ON_ERROR_STOP=1 "$@"; }
QUANDO=$(date +%Y%m%d_%H%M)
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT; chmod 755 "$TMP"; chown postgres: "$TMP"   # o pg_dump roda como postgres
mkdir -p "$DIR" && chmod 700 "$DIR"
ANOS_ROSTO=${ANOS_ROSTO:-5}; ANOS_GPS=${ANOS_GPS:-2}
# os prazos contam da DATA DO CANCELAMENTO (Bases > Cancelar); sem ela, de hoje
DATA_CANCEL=${DATA_CANCEL:-$(date +%Y-%m-%d)}
[[ "$DATA_CANCEL" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]] || { echo "DATA_CANCEL inválida: $DATA_CANCEL"; exit 1; }
# tabelas com prazo de descarte: rosto (biometria e o que se deriva dela) e GPS
ROSTO_TABS="faces face_nr1_api"; GPS_TABS="loc_batidas_api"
existentes() {   # $1 banco, $2 schema ('' = todos), resto = tabelas -> "schema.tabela" que existem
  local db=$1 sc=$2; shift 2
  local lista; lista=$(printf "'%s'," "$@"); lista=${lista%,}
  pg psql -d "$db" -tAXc "SELECT table_schema||'.'||table_name FROM information_schema.tables WHERE table_name IN ($lista) AND table_type='BASE TABLE'$( [ -n "$sc" ] && echo " AND table_schema='$sc'")"
}
# zip só com os DADOS dessas tabelas, conferido, e com a data de expiração anotada
zip_prazo() {   # $1 nome base do zip, $2 categoria, $3 anos, $4 banco, resto = schema.tabela
  local nome=$1 cat=$2 anos=$3 db=$4; shift 4
  [ $# -gt 0 ] || { echo "   (sem tabelas de $cat)"; return 0; }
  local args=(); for t in "$@"; do args+=(-t "$t"); done
  pg pg_dump -Fc -a -d "$db" "${args[@]}" -f "$TMP/$cat-$db.dump"
  local expira; expira=$(date -d "$DATA_CANCEL +$anos years" +%Y-%m-%d)
  printf 'PROJECT_ERP - %s do encerramento em %s\nTabelas: %s\nPRAZO: apagado automaticamente em %s (%s anos depois do cancelamento - INV-CLASS-001).\nRestaurar: pg_restore --data-only -d BANCO %s\n' \
    "$cat" "$(date -d "$DATA_CANCEL" '+%d/%m/%Y')" "$*" "$expira" "$anos" "$cat-$db.dump" > "$TMP/LEIA-ME-$cat.txt"
  local z="$DIR/${nome}_${cat}.zip"
  (cd "$TMP" && zip -q -9 "$z" "$cat-$db.dump" "LEIA-ME-$cat.txt")
  conferir_e_fechar "$z" "$cat-$db.dump"
  printf '%s\t%s\t%s\n' "$z" "$expira" "$cat" >> "$DIR/retencao.tsv"; chmod 600 "$DIR/retencao.tsv"
  echo "   $cat: expira em $expira"
}

# base -> "banco|schema"
onde() {
  case "$1" in
    acme) d=$(envv PG_DB_ACME); s=$(envv PG_SCHEMA_ACME); echo "${d:-project_erp}|${s:-project_erp_new}";;
    empresa2) d=$(envv PG_DB_EMPRESA2); s=$(envv PG_SCHEMA_EMPRESA2); echo "${d:-project_erp_2}|${s:-project_erp_new}";;
    *) [[ "$1" =~ ^[a-z][a-z0-9_]{2,29}$ ]] || return 0   # revisão Q2: nome fora do padrão não entra em SQL
       psqlm -c "SELECT ds_database||'|'||ds_schema FROM \"$MS\".tenants_api WHERE ds_tenant = '$1'";;
  esac
}
# revisão Q2: banco e schema vindos de tenants_api só seguem se forem nomes simples (vão para pg_dump/psql como superusuário)
nomes_ok() { [[ "$1" =~ ^[A-Za-z0-9_-]{1,63}$ ]] && [[ "$2" =~ ^[a-z][a-z0-9_]{2,62}$ ]]; }
todas() { echo acme; echo empresa2; psqlm -c "SELECT ds_tenant FROM \"$MS\".tenants_api WHERE ck_ativo ORDER BY 1" 2>/dev/null || true; }

conferir_e_fechar() {   # $1 = zip ; o resto = arquivos .dump dentro dele
  local zip=$1; shift
  unzip -tq "$zip" >/dev/null
  mkdir -p "$TMP/conf" && unzip -oq "$zip" -d "$TMP/conf" && chmod -R a+rX "$TMP/conf"
  for f in "$@"; do pg pg_restore --list "$TMP/conf/$f" >/dev/null; done
  sha256sum "$zip" > "$zip.sha256"
  chmod 600 "$zip" "$zip.sha256"
  echo "zip conferido: $zip ($(du -h "$zip" | cut -f1))  sha256 em $zip.sha256"
}

confirmar() {
  [ "$CONFIRMO" = sim ] && return 0   # CONFIRMO=sim: sem perguntar (testes)
  read -r -p "$2 Digite \"$1\" para confirmar: " r; [ "$r" = "$1" ] || { echo "cancelado"; exit 1; }
}

if [ "$ALVO" != "--servidor-todo" ]; then
  B=$ALVO
  [[ "$B" =~ ^[a-z0-9_-]+$ ]] || { echo "nome de base inválido: $B"; exit 1; }
  L=$(onde "$B"); [ -n "$L" ] || { echo "base não encontrada: $B"; exit 1; }
  DB=${L%%|*}; SC=${L#*|}
  nomes_ok "$DB" "$SC" || { echo "banco/schema com nome fora do padrão em tenants_api: $DB / $SC (corrija antes)"; exit 1; }
  # outra base no mesmo banco+schema: o dump levaria dados de outro cliente
  for o in $(todas); do
    [ "$o" = "$B" ] && continue
    [ "$(onde "$o" 2>/dev/null || true)" = "$L" ] && { echo "a base $B divide $DB/$SC com a base $o: separe antes (não dá para zipar só um cliente)"; exit 1; }
  done
  confirmar "$B" "Encerrar o cliente $B (banco $DB, schema $SC)?"
  echo "1/3 copiando o banco de $B..."
  # o dump principal leva a ESTRUTURA de tudo, mas não os dados de rosto e GPS (esses vão nos zips com prazo)
  EXCL=(); for t in $(existentes "$DB" "$SC" $ROSTO_TABS $GPS_TABS); do EXCL+=(--exclude-table-data="$t"); done
  pg pg_dump -Fc -d "$DB" -n "$SC" "${EXCL[@]}" -f "$TMP/$B.dump"
  # quem usava (sem senhas nem segredos) e os aparelhos, para o registro do encerramento
  psqlm -c "COPY (SELECT ds_login, ck_master, ck_ativo, dt_criacao, dt_ultimo_login FROM \"$MS\".usuarios_api WHERE ds_tenant = '$B' ORDER BY 1) TO STDOUT WITH CSV HEADER" > "$TMP/usuarios.csv"
  psqlm -c "COPY (SELECT ds_nome, ds_local, ck_ativo, dt_criacao, dt_ultimo_uso FROM \"$MS\".dispositivos_api WHERE ds_tenant = '$B' ORDER BY 1) TO STDOUT WITH CSV HEADER" > "$TMP/aparelhos.csv"
  cat > "$TMP/LEIA-ME.txt" <<EOF
PROJECT_ERP - encerramento do cliente $B em $(date '+%d/%m/%Y %H:%M')
Banco de origem: $DB  schema: $SC
$B.dump      banco do cliente (pg_dump -Fc). Restaurar:
             sudo -u postgres createdb BANCO_NOVO && sudo -u postgres pg_restore --no-owner -d BANCO_NOVO $B.dump
usuarios.csv quem tinha acesso (sem senhas)   aparelhos.csv  aparelhos cadastrados
Rostos/NR-1 e GPS estão em zips separados (_rosto e _gps), apagados 5 e 2 anos depois do cancelamento.
Este zip não tem descarte automático: guarde pelo prazo legal (ponto: 5 anos depois do fim do contrato, CLT art. 11).
EOF
  ZIP="$DIR/${B}_${QUANDO}.zip"
  echo "2/3 compactando e conferindo..."
  (cd "$TMP" && zip -q -9 "$ZIP" "$B.dump" usuarios.csv aparelhos.csv LEIA-ME.txt)
  conferir_e_fechar "$ZIP" "$B.dump"
  zip_prazo "${B}_${QUANDO}" rosto "$ANOS_ROSTO" "$DB" $(existentes "$DB" "$SC" $ROSTO_TABS)
  zip_prazo "${B}_${QUANDO}" gps "$ANOS_GPS" "$DB" $(existentes "$DB" "$SC" $GPS_TABS)
  echo "3/3 tirando a aplicação do cliente do ar..."
  psqlm <<SQL
UPDATE "$MS".sessoes_api SET ck_ativo = FALSE WHERE ds_tenant = '$B';
UPDATE "$MS".dispositivos_api SET ck_ativo = FALSE WHERE ds_tenant = '$B';
UPDATE "$MS".usuarios_api SET ck_ativo = FALSE WHERE ds_tenant = '$B' AND NOT COALESCE(ck_master, false);
DO \$\$ BEGIN IF to_regclass('"$MS".almox_cred_api') IS NOT NULL THEN UPDATE "$MS".almox_cred_api SET ck_ativo = FALSE WHERE ds_tenant = '$B'; END IF; END \$\$;
UPDATE "$MS".tenants_api SET ck_ativo = FALSE WHERE ds_tenant = '$B';
SQL
  case "$B" in acme|empresa2) echo "   (base fixa: os acessos foram desligados; para sumir da lista tire PG_DB_${B^^} do $APP/.env)";; esac
  if [ "$REMOVER" = 1 ]; then
    confirmar "apagar $B" "Apagar o schema $SC do banco $DB (o zip já está conferido)?"
    pg psql -d "$DB" -v ON_ERROR_STOP=1 -c "DROP SCHEMA \"$SC\" CASCADE"
    echo "   schema $SC apagado do servidor (a cópia está no zip)"
  else
    echo "   o banco continua no servidor (desligado). Para tirar depois: rode de novo com --remover-banco"
  fi
  echo "pronto: cliente $B encerrado. Copie $ZIP para fora do servidor."
  exit 0
fi

# ------------------------------ o servidor inteiro ------------------------------
confirmar "servidor todo" "Encerrar a aplicação inteira deste servidor (todos os clientes)?"
echo "1/3 copiando todos os bancos..."
BANCOS=$( { echo "$MDB"; for t in $(todas); do L=$(onde "$t" 2>/dev/null || true); [ -n "$L" ] && echo "${L%%|*}"; done; } | sort -u)
DUMPS=()
for d in $BANCOS; do
  pg psql -d "$d" -tAXc 'SELECT 1' >/dev/null 2>&1 || continue
  EXCL=(); for t in $(existentes "$d" "" $ROSTO_TABS $GPS_TABS); do EXCL+=(--exclude-table-data="$t"); done
  pg pg_dump -Fc -d "$d" "${EXCL[@]}" -f "$TMP/$d.dump"; DUMPS+=("$d.dump")
done
pg pg_dumpall --globals-only --no-role-passwords > "$TMP/papeis.sql"
EXTRA=(); [ -f "$APP/mfa.chave" ] && { install -m 644 "$APP/mfa.chave" "$TMP/mfa.chave"; EXTRA+=(mfa.chave); }
if ls /etc/credstore.encrypted/projecterp.* >/dev/null 2>&1; then mkdir -p "$TMP/credstore" && cp /etc/credstore.encrypted/projecterp.* "$TMP/credstore/" && chmod -R a+rX "$TMP/credstore"; EXTRA+=(credstore); fi
cat > "$TMP/LEIA-ME.txt" <<EOF
PROJECT_ERP - encerramento do servidor em $(date '+%d/%m/%Y %H:%M')
Bancos: $(echo $BANCOS)   (cada um em <banco>.dump, pg_dump -Fc)
papeis.sql   usuários do Postgres (sem senha)    mfa.chave  chave dos autenticadores (se havia)
Restaurar:   sudo -u postgres psql -f papeis.sql && sudo -u postgres createdb BANCO && sudo -u postgres pg_restore --no-owner -d BANCO BANCO.dump
Rostos/NR-1 e GPS estão em zips separados (_rosto e _gps), apagados 5 e 2 anos depois do cancelamento.
Este zip não tem descarte automático: guarde pelo prazo legal (ponto: 5 anos depois do fim do contrato, CLT art. 11).
EOF
ZIP="$DIR/servidor_${QUANDO}.zip"
echo "2/3 compactando e conferindo..."
(cd "$TMP" && zip -q -9 "$ZIP" "${DUMPS[@]}" papeis.sql LEIA-ME.txt "${EXTRA[@]}")
conferir_e_fechar "$ZIP" "${DUMPS[@]}"
for d in $BANCOS; do
  pg psql -d "$d" -tAXc 'SELECT 1' >/dev/null 2>&1 || continue
  zip_prazo "servidor_${QUANDO}_$d" rosto "$ANOS_ROSTO" "$d" $(existentes "$d" "" $ROSTO_TABS)
  zip_prazo "servidor_${QUANDO}_$d" gps "$ANOS_GPS" "$d" $(existentes "$d" "" $GPS_TABS)
done
echo "3/3 removendo a aplicação..."
if [ "$APP" = /opt/projecterp ]; then   # (com APP de teste os serviços do sistema não são tocados)
  systemctl disable --now projecterp-api projecterp-ngrok projecterp-backup.timer 2>/dev/null || true
  rm -f /usr/local/sbin/projecterp-backup.sh /etc/systemd/system/projecterp-api.service /etc/systemd/system/projecterp-ngrok.service /etc/systemd/system/projecterp-backup.service /etc/systemd/system/projecterp-backup.timer
  systemctl daemon-reload
fi
rm -rf "$APP"
echo "   serviços e $APP removidos"
if [ "$REMOVER" = 1 ]; then
  confirmar "apagar bancos" "Apagar os bancos ($(echo $BANCOS)) do Postgres (o zip já está conferido)?"
  for d in $BANCOS; do pg dropdb --if-exists "$d"; done
  echo "   bancos apagados do servidor (a cópia está no zip)"
else
  echo "   os bancos continuam no Postgres (parados). Para tirar depois: dropdb, com o zip guardado"
fi
echo "pronto. Copie $ZIP para fora do servidor."
