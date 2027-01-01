#!/usr/bin/env bash
# One-time hardening for a fresh Ubuntu or Debian server. Run as root: sudo bash deploy/server-setup.sh
# It sets up a firewall (only SSH, 80 and 443 are open), fail2ban for repeated SSH guessing, and automatic security updates.
# It does NOT change how you log in. Read DEPLOY.md before you turn off password login yourself.
set -euo pipefail

[ "$(id -u)" -eq 0 ] || { echo "Run this as root (sudo)."; exit 1; }
SSH_PORT="${SSH_PORT:-22}"

apt-get update -y
DEBIAN_FRONTEND=noninteractive apt-get install -y ufw fail2ban unattended-upgrades

# Firewall: deny everything coming in, then open only what the shop needs.
ufw default deny incoming
ufw default allow outgoing
if [ -n "${SSH_ALLOW_IP:-}" ]; then
  ufw allow from "$SSH_ALLOW_IP" to any port "$SSH_PORT" proto tcp    # SSH only from your own address
else
  ufw limit "$SSH_PORT"/tcp                                            # SSH from anywhere, with a limit on repeated tries
fi
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 443/udp
ufw --force enable

systemctl enable --now fail2ban
dpkg-reconfigure -f noninteractive unattended-upgrades || true

ufw status verbose
echo
echo "Done. Check that you can still open a NEW SSH session before you close this one."
echo "Also set the same rules in your hosting provider's firewall (security group), if it has one."
