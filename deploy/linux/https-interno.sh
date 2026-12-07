#!/usr/bin/env bash
# HTTPS na rede interna (N11, 30/10/2026) — roda como root no servidor.
# A rede da empresa bloqueia o link do Tailscale; para não depender do http da porta 3000, a API abre https na 3443 com
# um certificado da casa:
#   - autoridade da casa (CA, 10 anos):   /etc/projecterp/https-interno/ca.crt  (pública: vai fixada no app e se instala nos
#                                         PCs do escritório) e ca.key (só o root lê; não sai do servidor)
#   - certificado do servidor (2 anos):   IP 192.0.2.124 (e o que vier em IPS=...), em servidor.p12 para a API
#   projecterp-https-interno.sh [criar]   cria o que falta (não troca a CA se já existe), grava no .env, cifra a senha e reinicia
#   projecterp-https-interno.sh renovar   novo certificado do servidor com a MESMA CA (o app continua confiando)
#   projecterp-https-interno.sh status    validade e porta
set -euo pipefail
D=/etc/projecterp/https-interno; ENV=/opt/projecterp/.env
IPS="${IPS:-192.0.2.124}"
MODO="${1:-criar}"
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }
install -d -m 750 -o root -g projecterp "$D"
if [ "$MODO" = status ]; then
  [ -f "$D/ca.crt" ] && openssl x509 -in "$D/ca.crt" -noout -subject -enddate | sed 's/^/CA: /'
  [ -f "$D/servidor.crt" ] && openssl x509 -in "$D/servidor.crt" -noout -enddate -ext subjectAltName | sed 's/^/servidor: /'
  ss -tln | grep -q ':3443 ' && echo "porta 3443 no ar" || echo "porta 3443 fechada"
  exit 0
fi
if [ ! -f "$D/ca.key" ]; then
  openssl req -x509 -newkey rsa:3072 -sha256 -days 3650 -nodes -keyout "$D/ca.key" -out "$D/ca.crt" \
    -subj "/O=Acme/CN=PROJECT_ERP - autoridade da rede interna" \
    -addext "basicConstraints=critical,CA:TRUE,pathlen:0" -addext "keyUsage=critical,keyCertSign,cRLSign" 2>/dev/null
  chmod 600 "$D/ca.key"; chmod 644 "$D/ca.crt"
  echo "autoridade da casa criada"
fi
if [ "$MODO" = renovar ] || [ ! -f "$D/servidor.p12" ]; then
  SAN=$(echo "$IPS" | tr ' ,' '\n\n' | grep -v '^$' | sed 's/^/IP:/' | paste -sd, -)
  openssl req -newkey rsa:2048 -sha256 -nodes -keyout "$D/servidor.key" -out "$D/servidor.csr" -subj "/O=Acme/CN=PROJECT_ERP" 2>/dev/null
  printf 'subjectAltName=%s\nbasicConstraints=critical,CA:FALSE\nkeyUsage=critical,digitalSignature,keyEncipherment\nextendedKeyUsage=serverAuth\n' "$SAN" > "$D/ext.cnf"
  openssl x509 -req -in "$D/servidor.csr" -CA "$D/ca.crt" -CAkey "$D/ca.key" -CAcreateserial -days 730 -sha256 -extfile "$D/ext.cnf" -out "$D/servidor.crt" 2>/dev/null
  SENHA=$(openssl rand -hex 24)
  openssl pkcs12 -export -in "$D/servidor.crt" -inkey "$D/servidor.key" -certfile "$D/ca.crt" -name projecterp -passout "pass:$SENHA" -out "$D/servidor.p12"
  shred -u "$D/servidor.key" "$D/servidor.csr"; rm -f "$D/ext.cnf"
  chown root:projecterp "$D/servidor.p12"; chmod 640 "$D/servidor.p12"
  put() { if grep -q "^$1=" "$ENV"; then sed -i "s|^$1=.*|$1=$2|" "$ENV"; else echo "$1=$2" >> "$ENV"; fi; }
  cp -p "$ENV" "$ENV.antes-https.$(date +%Y%m%d%H%M%S)"
  put HTTPS_INTERNO_P12 "$D/servidor.p12"; put HTTPS_INTERNO_PORT 3443; put HTTPS_INTERNO_SENHA "$SENHA"
  # senha nova: se já estava cifrada, a cópia cifrada antiga sai para a nova valer
  rm -f /etc/credstore.encrypted/projecterp.HTTPS_INTERNO_SENHA
  sed -i '/LoadCredentialEncrypted=HTTPS_INTERNO_SENHA:/d' /etc/systemd/system/projecterp-api.service.d/credenciais.conf 2>/dev/null || true
  systemctl daemon-reload
  echo "certificado do servidor: $(openssl x509 -in "$D/servidor.crt" -noout -enddate) ($SAN)"
  # cifra a senha (e reinicia a API conferindo; volta sozinho se falhar)
  /usr/local/sbin/projecterp-cifrar-segredos.sh >/dev/null && echo "senha do certificado cifrada; API reiniciada" || { echo "!! cifrar falhou"; systemctl restart projecterp-api; }
fi
for i in $(seq 1 30); do ss -tln | grep -q ':3443 ' && break; sleep 2; done
"$0" status
echo "autoridade da casa (pública): $D/ca.crt"
