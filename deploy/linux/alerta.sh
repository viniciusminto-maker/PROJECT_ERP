#!/usr/bin/env bash
# Alerta do PROJECT_ERP (operação): confere o servidor a cada 5 min (projecterp-alerta.timer) e avisa por e-mail quando algo cai.
#   projecterp-alerta.sh              o de todo dia: confere, registra no journal (logger -t projecterp-alerta) e manda e-mail se mudou
#   projecterp-alerta.sh status       só mostra o resultado das conferências (não manda nada)
#   projecterp-alerta.sh testar       manda um e-mail de teste com a configuração atual
# Confere: serviço projecterp-api e postgresql, /api/health na PORT do /opt/projecterp/.env, backup do dia (arquivos e erros no
# backup.log), último teste de restauração, disco acima do limite e Tailscale/Funnel no ar (opcional: certificado do link público).
# Configuração em /etc/projecterp-alerta/alerta.conf (root, 600). NENHUM segredo fica neste script. Sem o arquivo, só vai para o journal.
#   SMTP_URL=smtps://smtp.exemplo.com.br:465      (ou smtp://...:587, que exige STARTTLS)
#   SMTP_USER=alerta@exemplo.com.br
#   SMTP_SENHA_ARQ=/etc/projecterp-alerta/smtp.senha  (só a senha, root, 600)
#   PARA=ti@exemplo.com.br,dono@exemplo.com.br
#   DE=alerta@exemplo.com.br
#   HEARTBEAT_URL=https://hc-ping.com/<uuid>      (opcional: monitor externo; sem ping no prazo = servidor fora)
#   URL_PUBLICA=https://servidor.tailnet-exemplo.ts.net:8443   (opcional: confere a validade do certificado do link público)
#   LIMITE_DISCO=85                               (opcional, %)
# Não repete e-mail: só manda quando a situação muda (inclusive quando volta ao normal) ou a cada 6 h enquanto houver problema.
set -uo pipefail
APP=${APP:-/opt/projecterp}
CONF=${ALERTA_CONF:-/etc/projecterp-alerta/alerta.conf}
ESTADO=${ALERTA_ESTADO:-/var/lib/projecterp-alerta}
ULTIMO=$ESTADO/ultimo
BK_DIR=${BK_DIR:-/var/backups/projecterp}
LOGD=${BK_LOG:-/var/log/projecterp}
REPETIR_S=$((6 * 3600))
MODO=${1:-rodar}
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }
install -d -m 700 "$ESTADO"
reg() { logger -t projecterp-alerta -p "user.${2:-info}" -- "$1"; }

# --- configuração (lida, nunca executada) ---
CONF_OK=0
if [ -f "$CONF" ]; then
  if [ "$(stat -c %u "$CONF")" = 0 ] && [ $(( 0$(stat -c %a "$CONF") & 022 )) = 0 ]; then CONF_OK=1
  else reg "ignorando $CONF: precisa ser do root e sem escrita para grupo/outros (chmod 600)" warning; fi
fi
cfg() { [ "$CONF_OK" = 1 ] || return 0; grep -oP "^$1=\K.*" "$CONF" | tail -1 | sed -e 's/^["'\'']//' -e 's/["'\'']$//' -e 's/\r$//'; }
SMTP_URL=$(cfg SMTP_URL); SMTP_USER=$(cfg SMTP_USER); SMTP_SENHA_ARQ=$(cfg SMTP_SENHA_ARQ)
PARA=$(cfg PARA); DE=$(cfg DE); HEARTBEAT_URL=$(cfg HEARTBEAT_URL); URL_PUBLICA=$(cfg URL_PUBLICA)
LIMITE_DISCO=$(cfg LIMITE_DISCO); [[ "$LIMITE_DISCO" =~ ^[0-9]+$ ]] || LIMITE_DISCO=85
HOST=$(hostname)

# --- conferências ---
problemas=()
falha() { problemas+=("$*"); }

conferir() {
  # API: o serviço e o /api/health (tenta por ~1 min: uma publicação reinicia a API e leva alguns segundos)
  local porta; porta=$(grep -oP '^PORT=\K.*' "$APP/.env" 2>/dev/null | tail -1 | tr -d "\"' \r"); porta=${porta:-3000}
  local ok=0 i saude=""
  for i in 1 2 3 4 5; do
    saude=$(curl -fsS -m 10 "http://127.0.0.1:$porta/api/health" 2>/dev/null) && { ok=1; break; }
    [ "$i" = 5 ] || sleep 15
  done
  systemctl is-active --quiet projecterp-api || falha "serviço projecterp-api parado ($(systemctl is-active projecterp-api 2>/dev/null))"
  [ $ok = 1 ] || falha "API não responde em http://127.0.0.1:$porta/api/health"
  # revisão A6: a API sobe mesmo com falha nas tabelas/migrações ou sem a trava de NSR único, e avisa aqui (detalhe no journal)
  case "$saude" in *'"degraded":true'*|*'"degradado":true'*) falha "API degradada: falha ao subir ou ao abrir uma base (veja journalctl -u projecterp-api)";; esac
  systemctl is-active --quiet postgresql || falha "PostgreSQL parado"

  # backup: o diário roda às 02:00; até as 03:00 confere o de ontem
  local dia dia_log
  if [ "$(date +%H)" -ge 3 ]; then dia=$(date +%Y%m%d); dia_log=$(date +%F)
  else dia=$(date -d yesterday +%Y%m%d); dia_log=$(date -d yesterday +%F); fi
  compgen -G "$BK_DIR/*_${dia}_*.dump.age" >/dev/null || falha "sem backup cifrado de $dia em $BK_DIR (sudo projecterp-backup.sh status)"
  local erros; erros=$(grep -E "^${dia_log}T" "$LOGD/backup.log" 2>/dev/null | grep -cE 'ERRO|FALHOU|falhou' || true)
  [ "${erros:-0}" = 0 ] || falha "backup.log de $dia_log tem $erros linha(s) de erro ($LOGD/backup.log)"
  # último teste de restauração (mensal): alguma base FALHOU no dia do último teste?
  if [ -s "$LOGD/restauracao.log" ]; then
    local ult; ult=$(tail -1 "$LOGD/restauracao.log" | cut -c1-10)
    grep -E "^$ult" "$LOGD/restauracao.log" | grep -q ' FALHOU ' && falha "o último teste de restauração ($ult) falhou ($LOGD/restauracao.log)"
  fi

  # disco
  local d
  while read -r d; do [ -n "$d" ] && falha "disco cheio: $d (limite ${LIMITE_DISCO}%)"; done < <(
    df -P -x tmpfs -x devtmpfs -x squashfs -x overlay 2>/dev/null |
    awk -v lim="$LIMITE_DISCO" 'NR > 1 { p = $5; sub("%", "", p); if (p + 0 > lim) print $6 " em " $5 }')

  # Tailscale e Funnel (o link dos aparelhos)
  if command -v tailscale >/dev/null; then
    tailscale status >/dev/null 2>&1 || falha "Tailscale fora ou deslogado (tailscale status)"
    tailscale funnel status 2>/dev/null | grep -q '443' || falha "Funnel sem a porta 443/8443 (tailscale funnel status)"
  else
    falha "tailscale não instalado"
  fi
  # certificado do link público (opcional): vence em menos de 14 dias?
  if [ -n "$URL_PUBLICA" ]; then
    local hp h p; hp=${URL_PUBLICA#https://}; hp=${hp%%/*}; h=${hp%%:*}; p=443; [ "$hp" = "$h" ] || p=${hp##*:}
    if ! echo | timeout 20 openssl s_client -connect "$h:$p" -servername "$h" 2>/dev/null | openssl x509 -noout -checkend $((14 * 86400)) >/dev/null 2>&1; then
      falha "certificado de $h:$p inacessível ou vence em menos de 14 dias"
    fi
  fi
}

# --- e-mail (curl smtp; a senha vai pelo stdin do curl, não aparece na lista de processos) ---
cabecalho() { printf '=?UTF-8?B?%s?=' "$(printf '%s' "$1" | base64 -w0)"; }
email() {
  local assunto=$1 corpo=$2
  [ -n "$SMTP_URL" ] && [ -n "$PARA" ] && [ -n "$DE" ] || { reg "e-mail não configurado ($CONF): só journal" notice; return 1; }
  local senha=""
  if [ -n "$SMTP_SENHA_ARQ" ]; then
    [ -f "$SMTP_SENHA_ARQ" ] && [ "$(stat -c %u "$SMTP_SENHA_ARQ")" = 0 ] && [ $(( 0$(stat -c %a "$SMTP_SENHA_ARQ") & 077 )) = 0 ] ||
      { reg "arquivo de senha $SMTP_SENHA_ARQ ausente ou sem chmod 600 do root" err; return 1; }
    senha=$(head -1 "$SMTP_SENHA_ARQ" | tr -d '\r\n')
  fi
  local msg rcpt=() r; msg=$(mktemp); chmod 600 "$msg"
  IFS=',' read -ra lista <<< "$PARA"
  for r in "${lista[@]}"; do r=$(echo "$r" | tr -d ' '); [ -n "$r" ] && rcpt+=(--mail-rcpt "$r"); done
  # tudo com LF e convertido para CRLF no fim (o SMTP pede CRLF)
  {
    printf 'From: %s\nTo: %s\nSubject: %s\nDate: %s\nMIME-Version: 1.0\nContent-Type: text/plain; charset=UTF-8\nContent-Transfer-Encoding: 8bit\n\n' \
      "$DE" "$PARA" "$(cabecalho "$assunto")" "$(LC_ALL=C date -R)"
    printf '%s\n' "$corpo"
  } | sed 's/$/\r/' > "$msg"
  local opts=(-sS -m 60 --url "$SMTP_URL" --mail-from "$DE" "${rcpt[@]}" -T "$msg")
  [[ "$SMTP_URL" == smtp://* ]] && opts+=(--ssl-reqd)
  local rc
  if [ -n "$SMTP_USER" ]; then
    local s=${senha//\\/\\\\}; s=${s//\"/\\\"}
    printf 'user = "%s:%s"\n' "$SMTP_USER" "$s" | curl -K - "${opts[@]}" >/dev/null 2>"$msg.err"; rc=$?
  else
    curl "${opts[@]}" >/dev/null 2>"$msg.err"; rc=$?
  fi
  [ $rc = 0 ] || reg "falha ao mandar e-mail (curl $rc): $(head -c 300 "$msg.err")" err
  rm -f "$msg" "$msg.err"; return $rc
}

# --- monitor externo (healthchecks.io e parecidos): ping a cada rodada; com problema, /fail ---
heartbeat() {
  [ -n "$HEARTBEAT_URL" ] || return 0
  if [ $# -gt 0 ]; then curl -fsS -m 10 --retry 2 -o /dev/null --data-raw "$1" "${HEARTBEAT_URL%/}/fail" 2>/dev/null
  else curl -fsS -m 10 --retry 2 -o /dev/null "$HEARTBEAT_URL" 2>/dev/null; fi || reg "heartbeat não chegou ao monitor externo" warning
}

case "$MODO" in
  rodar|status) ;;
  testar)
    email "[PROJECT_ERP] teste do alerta ($HOST)" "E-mail de teste do projecterp-alerta em $HOST, $(date '+%d/%m/%Y %H:%M')." && echo "e-mail de teste enviado para $PARA" || { echo "falhou: veja journalctl -t projecterp-alerta"; exit 1; }
    exit 0 ;;
  *) echo "uso: $0 [status|testar]"; exit 2 ;;
esac

conferir
if [ ${#problemas[@]} = 0 ]; then situacao="OK"; else situacao=$(printf '%s\n' "${problemas[@]}" | sort); fi

if [ "$MODO" = status ]; then
  echo "$situacao"; echo "configuração: $([ "$CONF_OK" = 1 ] && echo "$CONF" || echo "sem $CONF (só journal)")"
  [ -s "$ULTIMO" ] && echo "último aviso: $(date -d "@$(head -1 "$ULTIMO")" '+%d/%m/%Y %H:%M' 2>/dev/null)"
  exit 0
fi

# estado: 1ª linha = hora do último e-mail (epoch); o resto = situação anterior
agora=$(date +%s); ult_envio=0; anterior=""
if [ -s "$ULTIMO" ]; then ult_envio=$(head -1 "$ULTIMO"); [[ "$ult_envio" =~ ^[0-9]+$ ]] || ult_envio=0; anterior=$(tail -n +2 "$ULTIMO"); fi

if [ "$situacao" = OK ]; then heartbeat; else
  heartbeat "$situacao"
  while IFS= read -r l; do reg "PROBLEMA: $l" err; done <<< "$situacao"
fi

mandar=""
if [ "$situacao" != "$anterior" ]; then
  if [ "$situacao" = OK ]; then [ -n "$anterior" ] && mandar="normalizado"
  else mandar="problema"; fi
elif [ "$situacao" != OK ] && [ $((agora - ult_envio)) -ge $REPETIR_S ]; then
  mandar="lembrete"
fi

if [ -n "$mandar" ]; then
  case "$mandar" in
    normalizado) assunto="[PROJECT_ERP] normalizado em $HOST"; corpo="Tudo voltou ao normal em $(date '+%d/%m/%Y %H:%M').

Problemas que havia:
$anterior" ;;
    problema)    assunto="[PROJECT_ERP] PROBLEMA em $HOST (${#problemas[@]})"; corpo="Conferência de $(date '+%d/%m/%Y %H:%M') em $HOST:

$(printf -- '- %s\n' "${problemas[@]}")

Próximo aviso só se a situação mudar ou daqui a 6 h. Detalhes: journalctl -t projecterp-alerta; sudo projecterp-alerta.sh status" ;;
    lembrete)    assunto="[PROJECT_ERP] continua com PROBLEMA em $HOST (${#problemas[@]})"; corpo="Ainda sem solução em $(date '+%d/%m/%Y %H:%M'):

$(printf -- '- %s\n' "${problemas[@]}")" ;;
  esac
  reg "aviso ($mandar): $assunto" notice
  email "$assunto" "$corpo" || true
  ult_envio=$agora
fi

{ echo "$ult_envio"; echo "$situacao"; } > "$ULTIMO.novo" && chmod 600 "$ULTIMO.novo" && mv -f "$ULTIMO.novo" "$ULTIMO"
[ "$situacao" = OK ]
