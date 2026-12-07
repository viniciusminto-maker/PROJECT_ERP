#!/usr/bin/env bash
# Firewall do servidor (ufw): entra só o necessário. De fora, o acesso é pelo link HTTPS do Tailscale Funnel (que chega por
# dentro, em 127.0.0.1). A rede da empresa bloqueia o link do Tailscale, então o escritório e os celulares no Wi-Fi da empresa
# usam https://192.0.2.124:3443 (certificado da casa, projecterp-https-interno.sh). O http da 3000 FECHOU na rede (N11, 30/10/2026).
#   SSH 22 e HTTPS 3443 .. só das redes internas (192.168.x, 172.16–31.x, 10.x)
#   Administração 3100 ... FECHADA na rede (revisão N1, 29/10/2026): só pela tailnet (tailscale serve :10000)
#   SQL Server 1433 ...... só redes internas (do dono, fora do PROJECT_ERP)
#   AnyDesk 7070 / 50001 . só redes internas (suporte remoto do dono)
#   Tailscale 41641/udp .. liberado (é por ele que o link público chega)
# Rede de segurança: com --teste, desliga sozinho em 3 min se ninguém confirmar (ufw-desfaz cancelado no fim).
#   sudo bash firewall.sh            aplica
#   sudo bash firewall.sh --teste    aplica com volta automática em 3 min (confirme com: systemctl stop ufw-desfaz.timer)
set -euo pipefail
command -v ufw >/dev/null || apt-get install -y ufw
INTERNAS="192.168.0.0/16 172.16.0.0/12 10.0.0.0/8"

if [ "${1:-}" = "--teste" ]; then
  systemd-run --unit=ufw-desfaz --on-active=180 /usr/sbin/ufw --force disable >/dev/null
  echo "volta automática agendada em 3 min (cancelar: systemctl stop ufw-desfaz.timer)"
fi

ufw --force reset >/dev/null
ufw default deny incoming >/dev/null
ufw default allow outgoing >/dev/null
for r in $INTERNAS; do
  ufw allow from "$r" to any port 22 proto tcp comment 'SSH interno' >/dev/null
  ufw allow from "$r" to any port 3443 proto tcp comment 'https na rede interna (a rede da empresa bloqueia o link do Tailscale)' >/dev/null
  ufw allow from "$r" to any port 1433 proto tcp comment 'SQL Server do dono (interno)' >/dev/null
  ufw allow from "$r" to any port 7070 proto tcp comment 'AnyDesk (interno)' >/dev/null
  ufw allow from "$r" to any port 50001 proto udp comment 'AnyDesk (interno)' >/dev/null
done
ufw allow 41641/udp comment 'Tailscale (link publico)' >/dev/null
ufw allow in on tailscale0 comment 'rede Tailscale' >/dev/null
ufw --force enable >/dev/null
ufw status verbose | head -8
