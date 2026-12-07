#!/usr/bin/env bash
# Papéis do banco por cliente (revisão N5/N9 de 29/10/2026) — roda como root no servidor.
#   projecterp-papeis.sh simular   mostra o que faria (transação desfeita no fim)
#   projecterp-papeis.sh aplicar   aplica: master no schema projecterp_master, um papel de login por base (projecterp_<base>) e um para
#                              o master (projecterp_master), trilhas só SELECT/INSERT (dono projecterp_dono, sem login);
#                              grava PG_USER_*/PG_PASSWORD_* e PG_SCHEMA_MASTER no /opt/projecterp/.env e reinicia a API.
#   projecterp-papeis.sh reaplicar sem trocar senha: acerta tabelas/bases novas (rode depois de criar base pelo painel)
# Antes de aplicar: backup do dia (projecterp-backup.sh) e cópia do .env em /opt/projecterp/.env.antes-papeis.
# Voltar atrás: restaure o .env.antes-papeis e reinicie (as tabelas do master ficam em projecterp_master; com PG_SCHEMA_MASTER
# antigo a API recria vazias — então, para voltar, mova de volta com ALTER TABLE projecterp_master.<t> SET SCHEMA <antigo>).
set -euo pipefail
MODO="${1:-simular}"
ENV=/opt/projecterp/.env
SQL=/usr/local/share/projecterp-papeis.sql
MASTER_NOVO=projecterp_master
DONO=projecterp_dono
[ -f "$SQL" ] || { echo "falta $SQL (vem com a publicação)"; exit 2; }

val() { grep -oP "^$1=\K.*" "$ENV" | tail -1 | tr -d '"' || true; }
DB_MASTER="$(val PG_DB_MASTER)"; DB_MASTER="${DB_MASTER:-project_erp}"
SCH_ANTIGO="$(val PG_SCHEMA_MASTER)"; SCH_ANTIGO="${SCH_ANTIGO:-project_erp_new}"
PSQL=(sudo -u postgres psql -v ON_ERROR_STOP=1 -X -q -t -A)

# bases: as fixas do .env + as criadas pelo painel (tenants_api); base -> banco:schema
declare -A BANCO SCHEMA
for b in acme empresa2; do
  B=${b^^}; db="$(val PG_DB_$B)"; sc="$(val PG_SCHEMA_$B)"
  BANCO[$b]="${db:-$([ $b = acme ] && echo project_erp || echo project_erp_2)}"; SCHEMA[$b]="${sc:-project_erp_new}"
done
SCH_TEN="$SCH_ANTIGO"; [ "$MODO" = reaplicar ] && SCH_TEN="$MASTER_NOVO"
# revisão Q2: só nomes simples entram nos comandos (psql como superusuário); o resto é pulado com aviso
while IFS='|' read -r id db sc; do
  [ -n "$id" ] || continue
  if [[ "$id" =~ ^[a-z][a-z0-9_]{2,29}$ && "$db" =~ ^[A-Za-z0-9_-]{1,63}$ && "$sc" =~ ^[a-z][a-z0-9_]{2,62}$ ]]; then BANCO[$id]="$db"; SCHEMA[$id]="$sc"
  else echo "  (base com nome fora do padrão em tenants_api — pulada: $id)"; fi
done < <(
  "${PSQL[@]}" -d "$DB_MASTER" -c "SELECT ds_tenant, ds_database, ds_schema FROM \"$SCH_TEN\".tenants_api WHERE ck_ativo" 2>/dev/null || true)
# base cujo banco não existe (ex.: empresa2 sem banco próprio) fica de fora
for b in "${!BANCO[@]}"; do
  "${PSQL[@]}" -d postgres -c "SELECT 1 FROM pg_database WHERE datname = '${BANCO[$b]}'" | grep -q 1 || { echo "  (base $b: banco ${BANCO[$b]} não existe — pulada)"; unset "BANCO[$b]"; }
done

senha() { openssl rand -hex 24; }
declare -A SENHA
ROTEIRO=$(mktemp); chmod 600 "$ROTEIRO"; trap 'rm -f "$ROTEIRO"' EXIT
{
  echo "BEGIN;"
  cat "$SQL"
  if [ "$MODO" != reaplicar ]; then
    SENHA[master]=$(senha); echo "SELECT pg_temp.projecterp_papel('projecterp_master', '${SENHA[master]}');"
  fi
  echo "SELECT pg_temp.projecterp_separar_master('$SCH_ANTIGO', '$MASTER_NOVO');"
  echo "SELECT pg_temp.projecterp_aplicar('$MASTER_NOVO', 'projecterp_master', '$DONO');"
  echo "COMMIT;"
} > "$ROTEIRO.master"
mv "$ROTEIRO.master" "$ROTEIRO"
[ "$MODO" = simular ] && sed -i 's/^COMMIT;$/ROLLBACK;/' "$ROTEIRO"
echo "== master ($DB_MASTER: $SCH_ANTIGO -> $MASTER_NOVO)"
"${PSQL[@]}" -d "$DB_MASTER" -f "$ROTEIRO"

# um papel por base; bases no mesmo banco+schema dividem o papel (é o mesmo dado)
declare -A PAPEL_DO
for b in "${!BANCO[@]}"; do
  chave="${BANCO[$b]}:${SCHEMA[$b]}"
  [ -n "${PAPEL_DO[$chave]:-}" ] && continue
  PAPEL_DO[$chave]="projecterp_$b"
  p="projecterp_$b"
  {
    echo "BEGIN;"; cat "$SQL"
    if [ "$MODO" != reaplicar ]; then SENHA[$b]=$(senha); echo "SELECT pg_temp.projecterp_papel('$p', '${SENHA[$b]}');"; fi
    echo "SELECT pg_temp.projecterp_aplicar('${SCHEMA[$b]}', '$p', '$DONO');"
    echo "$([ "$MODO" = simular ] && echo ROLLBACK || echo COMMIT);"
  } > "$ROTEIRO"
  echo "== base $b (${BANCO[$b]}.${SCHEMA[$b]}) -> $p"
  "${PSQL[@]}" -d "${BANCO[$b]}" -f "$ROTEIRO"
done

[ "$MODO" = simular ] && { echo "simulação: nada foi gravado"; exit 0; }
[ "$MODO" = reaplicar ] && { echo "reaplicado (senhas mantidas)"; exit 0; }

# .env: guarda a cópia, troca/acrescenta as chaves e reinicia
cp -p "$ENV" "$ENV.antes-papeis.$(date +%Y%m%d%H%M%S)"
put() { if grep -q "^$1=" "$ENV"; then sed -i "s|^$1=.*|$1=$2|" "$ENV"; else echo "$1=$2" >> "$ENV"; fi; }
put PG_SCHEMA_MASTER "$MASTER_NOVO"
put PG_USER_MASTER projecterp_master; put PG_PASSWORD_MASTER "${SENHA[master]}"
for b in "${!BANCO[@]}"; do
  B=${b^^}; p="${PAPEL_DO[${BANCO[$b]}:${SCHEMA[$b]}]}"; s=""
  for x in "${!SENHA[@]}"; do [ "projecterp_$x" = "$p" ] && s="${SENHA[$x]}"; done
  put "PG_USER_$B" "$p"; put "PG_PASSWORD_$B" "$s"
done
chmod 600 "$ENV"; chown projecterp:projecterp "$ENV"
systemctl restart projecterp-api
PORTA="$(val PORT)"; PORTA="${PORTA:-3000}"
for i in $(seq 1 60); do curl -fs "http://127.0.0.1:$PORTA/api/health" >/dev/null && { echo "papéis aplicados; API no ar"; break; }; sleep 1; done
# tabelas que a API cria ao subir também viram trilha/papel
sleep 5; "$0" reaplicar
# as senhas novas (PG_PASSWORD_<BASE>) saem do .env em texto e ficam só cifradas (POL-CRIPTO-001 §6.2; volta sozinho se falhar)
[ -x /usr/local/sbin/projecterp-cifrar-segredos.sh ] && /usr/local/sbin/projecterp-cifrar-segredos.sh || echo "!! cifre as senhas novas: sudo projecterp-cifrar-segredos.sh"
