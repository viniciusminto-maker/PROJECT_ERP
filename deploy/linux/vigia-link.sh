#!/usr/bin/env bash
# Vigia do link público (Tailscale Funnel), rodado pelo projecterp-vigia.timer a cada 3 min. Se caiu, religa sozinho.
# O servidor NÃO consegue abrir o próprio link público (a rede corta a volta), então o vigia confere o que dá para ver
# daqui de dentro, e só age quando o mesmo problema aparece em DUAS rodadas seguidas (6 min) — nada de mexer à toa:
#   API local parada ...................... reinicia projecterp-api
#   tailscaled parado ..................... reinicia tailscaled
#   Tailscale desconectado/parado ......... tailscale up (deslogado: só avisa — precisa do login do dono)
#   Funnel sem configuração ............... liga o Funnel de novo (443 e 8443 = sistema); 10000 (bases) só na tailnet, nunca pública
#   nome fora do DNS público (Google/CF) .. reset do Funnel e liga de novo (foi o que destravou a 1ª publicação)
# Sem internet (DNS público não responde), não mexe no Funnel. Log: journalctl -u projecterp-vigia
set -u
PORTA=$(grep -oP '^PORT=\K.*' /opt/projecterp/.env 2>/dev/null || echo 3000)
EST=/run/projecterp-vigia; mkdir -p "$EST"
# 8443: a rede da empresa corta o *.ts.net na 443, na 8443 passa (o QR do app e o escritório usam a 8443)
# 10000 = endereço de ADMINISTRAÇÃO (bases de clientes e criação de banco), ligado à porta ADMIN_PORT da API.
#   Revisão N1 (29/10/2026): NÃO é mais público. É "tailscale serve" (só a tailnet: quem tem o Tailscale logado na conta).
ADMIN=$(grep -oP '^ADMIN_PORT=\K.*' /opt/projecterp/.env 2>/dev/null || echo 3100)
PORTAS_PUB="443 8443"
ligar() {
  for p in $PORTAS_PUB; do tailscale funnel --bg --https=$p "$PORTA" >/dev/null 2>&1; done
  ligar_admin
}
ligar_admin() {
  [ "$ADMIN" = 0 ] && return
  tailscale funnel --https=10000 off >/dev/null 2>&1          # se estava pública, deixa de estar
  tailscale serve --bg --https=10000 "$ADMIN" >/dev/null 2>&1  # só tailnet
}

# conta rodadas seguidas com o mesmo problema; age na 2ª
falhou() { local n=$(( $(cat "$EST/$1" 2>/dev/null || echo 0) + 1 )); echo "$n" > "$EST/$1"; [ "$n" -ge 2 ]; }
ok() { rm -f "$EST/$1"; }

# 1) API local
if curl -fsS -m 10 "http://127.0.0.1:$PORTA/api/health" >/dev/null 2>&1; then ok api
elif falhou api; then echo "API parada em 127.0.0.1:$PORTA: reiniciando projecterp-api"; systemctl restart projecterp-api; ok api; fi

# 2) tailscaled
if ! systemctl is-active -q tailscaled; then
  echo "tailscaled parado: reiniciando"; systemctl restart tailscaled; sleep 15
fi
ST=$(tailscale status --json 2>/dev/null)
ESTADO=$(echo "$ST" | jq -r '.BackendState // empty')
NOME=$(echo "$ST" | jq -r '.Self.DNSName // empty' | sed 's/\.$//')
ONLINE=$(echo "$ST" | jq -r '.Self.Online // false')
case "$ESTADO" in
  Running) ok tsestado ;;
  NeedsLogin|NeedsMachineAuth) echo "ATENÇÃO: Tailscale deslogado ($ESTADO) — precisa do login do dono: tailscale up --hostname=projecterp"; exit 1 ;;
  *) if falhou tsestado; then echo "Tailscale em '$ESTADO': tailscale up"; tailscale up --hostname=projecterp >/dev/null 2>&1; ok tsestado; fi; exit 0 ;;
esac
if [ "$ONLINE" = "true" ]; then ok online
elif falhou online; then echo "Tailscale sem conexão com a coordenação: reiniciando tailscaled"; systemctl restart tailscaled; ok online; exit 0; fi

# 3) Funnel configurado
FS=$(tailscale funnel status 2>/dev/null); FALTA=""
for p in $PORTAS_PUB; do
  if [ "$p" = 443 ]; then echo "$FS" | grep -qE "ts\.net \(Funnel on\)" || FALTA="$FALTA $p"
  else echo "$FS" | grep -qE ":$p \(Funnel on\)" || FALTA="$FALTA $p"; fi
done
if [ -z "$FALTA" ]; then ok funnel
else echo "Funnel sem a(s) porta(s)$FALTA: ligando de novo"; ligar; exit 0; fi
# administração: nunca pública; tem que estar na tailnet
if [ "$ADMIN" != 0 ]; then
  if echo "$FS" | grep -qE ":10000 \(Funnel on\)"; then echo "Administração (10000) estava PÚBLICA: voltando para só tailnet"; ligar_admin
  elif ! tailscale serve status 2>/dev/null | grep -qE ":10000"; then echo "Administração (10000) fora da tailnet: ligando"; ligar_admin; fi
fi

# 4) nome no DNS público
RESP=""
for u in "https://dns.google/resolve?name=$NOME&type=A" "https://cloudflare-dns.com/dns-query?name=$NOME&type=A"; do
  RESP=$(curl -s -m 10 -H 'accept: application/dns-json' "$u") && [ -n "$RESP" ] && break
done
[ -n "$RESP" ] || exit 0   # sem internet: nada a fazer agora
if echo "$RESP" | jq -e '.Answer[]? | select(.type == 1)' >/dev/null 2>&1; then ok dns
elif falhou dns; then
  echo "$NOME fora do DNS público: reset do Funnel e liga de novo"
  tailscale funnel reset >/dev/null 2>&1; sleep 2; ligar; ok dns
fi
exit 0
