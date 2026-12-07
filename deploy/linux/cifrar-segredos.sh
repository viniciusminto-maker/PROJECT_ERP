#!/usr/bin/env bash
# POL-CRIPTO-001 §6.2 — segredos fora de arquivo não cifrado.
# Tira os segredos do /opt/projecterp/.env (senhas, tokens) e o /opt/projecterp/mfa.chave e grava CIFRADOS com systemd-creds
# (AES-256-GCM; chave do host em /var/lib/systemd/credential.secret, só o root lê; com TPM2 a chave fica no chip).
# O serviço recebe os valores só em memória (LoadCredentialEncrypted -> $CREDENTIALS_DIRECTORY) e a API lê de lá.
#   sudo projecterp-cifrar-segredos.sh            cifra, reinicia e confere (se falhar, volta tudo como estava)
#   sudo projecterp-cifrar-segredos.sh --status   mostra o que está cifrado
set -euo pipefail
APP=${APP:-/opt/projecterp}; CS=/etc/credstore.encrypted; SVC=projecterp-api
DROP=/etc/systemd/system/$SVC.service.d/credenciais.conf
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }
if [ "${1:-}" = "--status" ]; then
  ls -la "$CS" 2>/dev/null | grep projecterp || echo "nenhum segredo cifrado"
  [ -f "$DROP" ] && grep LoadCredentialEncrypted "$DROP" | sed 's/:.*//' || true
  echo "segredos ainda em texto no .env: $(grep -cE '^[A-Z0-9_]*(PASSWORD|SENHA|TOKEN|SECRET|_CHAVE|PASSWORD_[A-Z0-9_]+)=' "$APP/.env" || true)"
  [ -f "$APP/mfa.chave" ] && echo "ATENÇÃO: $APP/mfa.chave ainda existe em texto" || echo "mfa.chave: só cifrada"
  exit 0
fi
command -v systemd-creds >/dev/null || { echo "systemd-creds não existe neste servidor"; exit 1; }
install -d -m 700 "$CS"; install -d -m 755 "$(dirname "$DROP")"

# segredos do .env: nomes com PASSWORD, SENHA, TOKEN, SECRET ou _CHAVE, também com sufixo (PG_PASSWORD_<BASE> dos papéis por cliente)
mapfile -t CHAVES < <(grep -oE '^[A-Z0-9_]*(PASSWORD|SENHA|TOKEN|SECRET|_CHAVE|PASSWORD_[A-Z0-9_]+)=' "$APP/.env" | tr -d '=' | sort -u)
TEM_MFA=0; [ -f "$APP/mfa.chave" ] && TEM_MFA=1
[ ${#CHAVES[@]} -gt 0 ] || [ $TEM_MFA = 1 ] || { echo "nada a cifrar (já está tudo cifrado?)"; exec "$0" --status; }

# cópia para voltar atrás se a API não subir (só o root lê; apagada com shred no fim)
BK=$(mktemp -d /root/.projecterp-cifrar.XXXXXX); chmod 700 "$BK"
cp -a "$APP/.env" "$BK/.env"; [ $TEM_MFA = 1 ] && cp -a "$APP/mfa.chave" "$BK/mfa.chave"
[ -f "$DROP" ] && cp -a "$DROP" "$BK/credenciais.conf"
voltar() {
  echo "!! falhou: voltando como estava"
  cp -a "$BK/.env" "$APP/.env"; [ -f "$BK/mfa.chave" ] && cp -a "$BK/mfa.chave" "$APP/mfa.chave"
  if [ -f "$BK/credenciais.conf" ]; then cp -a "$BK/credenciais.conf" "$DROP"; else rm -f "$DROP"; fi
  systemctl daemon-reload; systemctl restart "$SVC"; sleep 8
  echo "API: $(curl -s -m 5 http://127.0.0.1:"$PORTA"/api/health || echo fora)"
  find "$BK" -type f -exec shred -u {} \; ; rmdir "$BK"; exit 1
}
PORTA=$(grep -oP '^PORT=\K.*' "$APP/.env" || echo 3000)
trap voltar ERR

linhas=()
for k in "${CHAVES[@]}"; do
  grep -E "^$k=" "$APP/.env" | tail -1 | cut -d= -f2- | sed -E 's/^"(.*)"$/\1/; s/^'"'"'(.*)'"'"'$/\1/' | tr -d '\n' \
    | systemd-creds encrypt --name="$k" - "$CS/projecterp.$k"
  linhas+=("LoadCredentialEncrypted=$k:$CS/projecterp.$k")
done
if [ $TEM_MFA = 1 ]; then
  tr -d '\n' < "$APP/mfa.chave" | systemd-creds encrypt --name=MFA_CHAVE - "$CS/projecterp.MFA_CHAVE"
  linhas+=("LoadCredentialEncrypted=MFA_CHAVE:$CS/projecterp.MFA_CHAVE")
fi
# mantém as credenciais já cifradas antes (rodar de novo não perde nenhuma)
for f in "$CS"/projecterp.*; do n=${f##*/projecterp.}; printf '%s\n' "${linhas[@]}" | grep -q "^LoadCredentialEncrypted=$n:" || linhas+=("LoadCredentialEncrypted=$n:$f"); done
chmod 600 "$CS"/projecterp.*
{ echo "# gerado por projecterp-cifrar-segredos.sh: segredos cifrados (POL-CRIPTO-001 §6.2)"; echo "[Service]"; printf '%s\n' "${linhas[@]}"; } > "$DROP"

# tira os valores em texto
for k in "${CHAVES[@]}"; do sed -i "/^$k=/d" "$APP/.env"; done
[ $TEM_MFA = 1 ] && shred -u "$APP/mfa.chave"
systemctl daemon-reload; systemctl restart "$SVC"

# confere: API no ar, banco respondendo (login falso = 401/400, não 500), credenciais entregues e a chave do MFA NÃO recriada
for i in $(seq 1 30); do curl -fs -m 3 "http://127.0.0.1:$PORTA/api/health" >/dev/null && break; sleep 2; done
curl -fs -m 5 "http://127.0.0.1:$PORTA/api/health" >/dev/null
cod=$(curl -s -o /dev/null -w '%{http_code}' -m 10 -H 'Content-Type: application/json' -d '{"login":"verificacao.cifra","senha":"x"}' "http://127.0.0.1:$PORTA/api/auth/login")
[[ "$cod" =~ ^(400|401|403|429)$ ]] || { echo "login de teste respondeu $cod (banco?)"; false; }
for k in "${CHAVES[@]}"; do [ -f "/run/credentials/$SVC.service/$k" ] || { echo "credencial $k não chegou ao serviço"; false; }; done
if [ $TEM_MFA = 1 ]; then
  [ -f "/run/credentials/$SVC.service/MFA_CHAVE" ] || { echo "MFA_CHAVE não chegou ao serviço"; false; }
  [ ! -f "$APP/mfa.chave" ] || { echo "a API criou outra mfa.chave (não leu a cifrada)"; false; }
fi
trap - ERR
# a cópia tem .env (arquivo com ponto): find pega todos
find "$BK" -type f -exec shred -u {} \; ; rmdir "$BK"
echo "pronto: ${#CHAVES[@]} segredo(s) do .env$( [ $TEM_MFA = 1 ] && echo ' + mfa.chave') agora só cifrados em $CS."
"$0" --status
