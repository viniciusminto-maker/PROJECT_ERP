#!/usr/bin/env bash
# Cancelamento e retenção (docs/conformidade/TERMO-cancelamento-manual.md). NADA é apagado automaticamente.
# Roda todo dia pelo projecterp-retencao.timer:
#   1) cliente cancelado no painel cuja data chegou: a base SAI DO AR (usuários, aparelhos, sessões e a base desligados).
#      Não faz zip nem apaga: guardar em zip (projecterp-encerrar-cliente.sh) e descartar são feitos à mão pelo responsável.
#   2) zips de ROSTO (5 anos) e GPS (2 anos) com prazo vencido: só AVISA (retencao.log e journal).
#   sudo projecterp-retencao.sh                       o de todo dia (tira do ar o que chegou na data; lista os vencidos)
#   sudo projecterp-retencao.sh --simular             só mostra
#   sudo projecterp-retencao.sh --descartar ZIP       descarte MANUAL de um zip vencido (pede confirmação; fica no log)
set -euo pipefail
DIR=${DIR:-/var/backups/projecterp/encerrados}
LISTA="$DIR/retencao.tsv"; LOG="$DIR/retencao.log"
SIMULAR=0; [ "${1:-}" = "--simular" ] && SIMULAR=1
DESCARTAR=""; [ "${1:-}" = "--descartar" ] && DESCARTAR=${2:?informe o zip}
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }
HOJE=$(date +%Y-%m-%d)

# 1) clientes cancelados no painel (Bases > Cancelar) cuja data chegou: só tira do ar
APP=${APP:-/opt/projecterp}; install -d -m 700 "$DIR"
envv() { [ -f "$APP/.env" ] && grep -E "^$1=" "$APP/.env" | tail -1 | cut -d= -f2- | tr -d "\"'" || true; }
MDB=$(envv PG_DB_MASTER); MDB=${MDB:-project_erp}; MS=$(envv PG_SCHEMA_MASTER); MS=${MS:-project_erp_new}
psqlm() { sudo -u postgres psql -d "$MDB" -tAX -v ON_ERROR_STOP=1 "$@"; }
if [ "$SIMULAR" = 0 ] && [ -z "$DESCARTAR" ] && [ "$(psqlm -c "SELECT to_regclass('\"$MS\".bases_cancelamento_api') IS NOT NULL" 2>/dev/null)" = t ]; then
  psqlm -F $'\t' -c "SELECT ds_tenant, dt_cancelamento FROM \"$MS\".bases_cancelamento_api WHERE ds_situacao = 'pendente' AND dt_cancelamento <= current_date ORDER BY 2" |
  while IFS=$'\t' read -r base dcanc; do
    [[ "$base" =~ ^[a-z0-9_-]+$ ]] || continue
    # guarda quem estava ativo: o "Ativar" do painel religa exatamente esses
    psqlm -c "UPDATE \"$MS\".bases_cancelamento_api c SET ds_reativar = jsonb_build_object(
        'usuarios', COALESCE((SELECT jsonb_agg(DISTINCT x) FROM (SELECT jsonb_array_elements_text(COALESCE(c.ds_reativar->'usuarios','[]'::jsonb)) x
                     UNION SELECT ds_login FROM \"$MS\".usuarios_api WHERE ds_tenant = '$base' AND ck_ativo AND NOT COALESCE(ck_master,false)) u), '[]'::jsonb),
        'aparelhos', COALESCE((SELECT jsonb_agg(DISTINCT x::int) FROM (SELECT jsonb_array_elements_text(COALESCE(c.ds_reativar->'aparelhos','[]'::jsonb)) x
                     UNION SELECT pk_id_dispositivo::text FROM \"$MS\".dispositivos_api WHERE ds_tenant = '$base' AND ck_ativo) a), '[]'::jsonb),
        'tenant', COALESCE((c.ds_reativar->>'tenant')::boolean, false) OR EXISTS (SELECT 1 FROM \"$MS\".tenants_api WHERE ds_tenant = '$base' AND ck_ativo))
      WHERE c.ds_tenant = '$base'" >/dev/null
    # só tira do ar (o zip e o descarte são manuais)
    psqlm -c "UPDATE \"$MS\".usuarios_api SET ck_ativo = FALSE WHERE ds_tenant = '$base' AND ck_ativo AND NOT COALESCE(ck_master,false);
              UPDATE \"$MS\".dispositivos_api SET ck_ativo = FALSE WHERE ds_tenant = '$base' AND ck_ativo;
              UPDATE \"$MS\".sessoes_api SET ck_ativo = FALSE WHERE ds_tenant = '$base';
              UPDATE \"$MS\".tenants_api SET ck_ativo = FALSE WHERE ds_tenant = '$base';
              UPDATE \"$MS\".bases_cancelamento_api SET ds_situacao = 'offline', dt_processado = NOW(), ds_resultado = 'fora do ar pela rotina diária' WHERE ds_tenant = '$base'" >/dev/null
    echo "$(date '+%Y-%m-%d %H:%M:%S')	FORA DO AR	$base	cancelado em $dcanc" >> "$LOG"; chmod 600 "$LOG"
    echo "cancelamento: $base fora do ar (cancelado em $dcanc); nada foi apagado"
  done
fi

# 1b) cliente RESTAURADO depois do encerramento: os zips dele perdem o prazo de descarte (ficam guardados) e a linha vira "desfeito"
if [ "$SIMULAR" = 0 ] && [ -z "$DESCARTAR" ] && [ "$(psqlm -c "SELECT to_regclass('\"$MS\".bases_cancelamento_api') IS NOT NULL" 2>/dev/null)" = t ]; then
  for base in $(psqlm -c "SELECT ds_tenant FROM \"$MS\".bases_cancelamento_api WHERE ds_situacao = 'restaurado'"); do
    [[ "$base" =~ ^[a-z0-9_-]+$ ]] || continue
    tirados=0
    if [ -f "$LISTA" ]; then
      NOVA=$(mktemp); grep -v -F "$DIR/${base}_" "$LISTA" > "$NOVA" || true
      tirados=$(( $(wc -l < "$LISTA") - $(wc -l < "$NOVA") ))
      install -m 600 "$NOVA" "$LISTA"; rm -f "$NOVA"
    fi
    echo "$(date '+%Y-%m-%d %H:%M:%S')	RESTAURADO	$base	$tirados zip(s) sem prazo de descarte" >> "$LOG"; chmod 600 "$LOG"
    psqlm -c "UPDATE \"$MS\".bases_cancelamento_api SET ds_situacao = 'desfeito', ds_resultado = COALESCE(ds_resultado,'') || ' | zips sem prazo de descarte' WHERE ds_tenant = '$base'" >/dev/null
    echo "restaurado: $base ($tirados zip(s) ficam guardados sem prazo)"
  done
fi

# 2) zips de rosto/GPS com prazo vencido: descarte MANUAL (--descartar ZIP); o dia a dia só avisa
[ -f "$LISTA" ] || { echo "nada com prazo de descarte ($LISTA não existe)"; exit 0; }
if [ -n "$DESCARTAR" ]; then
  linha=$(awk -F'\t' -v z="$DESCARTAR" '$1 == z' "$LISTA")
  [ -n "$linha" ] || { echo "este zip não está na lista de retenção: $DESCARTAR"; exit 1; }
  IFS=$'\t' read -r zip expira cat <<< "$linha"
  case "$cat" in rosto|gps) ;; *) echo "só zips de rosto ou GPS são descartados aqui"; exit 1;; esac
  [[ "$zip" == "$DIR"/*_"$cat".zip ]] || { echo "fora da pasta: $zip"; exit 1; }
  [[ "$expira" > "$HOJE" ]] && { echo "o prazo deste zip só vence em $expira"; exit 1; }
  read -r -p "Descartar $zip ($cat, venceu em $expira)? Escreva DESCARTAR para confirmar: " ok
  [ "$ok" = "DESCARTAR" ] || { echo "cancelado"; exit 1; }
  sha=$( [ -f "$zip.sha256" ] && cut -d' ' -f1 "$zip.sha256" || echo "-")
  [ -f "$zip" ] && shred -u "$zip"; rm -f "$zip.sha256"
  awk -F'\t' -v z="$zip" '$1 != z' "$LISTA" > "$LISTA.novo" && install -m 600 "$LISTA.novo" "$LISTA" && rm -f "$LISTA.novo"
  echo "$(date '+%Y-%m-%d %H:%M:%S')	DESCARTADO (manual por ${SUDO_USER:-root})	$cat	venceu=$expira	$zip	sha256=$sha" >> "$LOG"; chmod 600 "$LOG"
  echo "descartado: $zip"; exit 0
fi
n=0
while IFS=$'\t' read -r zip expira cat; do
  [ -n "${zip:-}" ] || continue
  case "$cat" in rosto|gps) ;; *) continue;; esac
  [[ "$expira" > "$HOJE" ]] && continue
  echo "VENCIDO (aguarda descarte manual): $zip ($cat, venceu em $expira) -> sudo projecterp-retencao.sh --descartar $zip"; n=$((n + 1))
done < "$LISTA"
[ "$SIMULAR" = 1 ] || [ $n = 0 ] || { echo "$(date '+%Y-%m-%d %H:%M:%S')	AVISO	$n zip(s) vencido(s) aguardando descarte manual" >> "$LOG"; chmod 600 "$LOG"; }
echo "retenção: $n zip(s) vencido(s) aguardando descarte manual; nada foi apagado"