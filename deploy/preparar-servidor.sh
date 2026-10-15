#!/bin/sh
# Prepara uma VM Ubuntu nova (Oracle Cloud Always Free): Docker, firewall da VM e
# backup diário às 3h. Rodar uma vez, de dentro de deploy/ no repositório clonado.
set -eu
cd "$(dirname "$0")"

sudo apt-get update
sudo apt-get install -y docker.io docker-compose-v2 rclone curl
sudo usermod -aG docker "$USER"

# A imagem Ubuntu da Oracle recusa tudo além do SSH no firewall da própria VM.
for porta in 80 443; do
	sudo iptables -C INPUT -p tcp --dport "$porta" -m conntrack --ctstate NEW -j ACCEPT 2> /dev/null \
		|| sudo iptables -I INPUT -p tcp --dport "$porta" -m conntrack --ctstate NEW -j ACCEPT
done
if command -v netfilter-persistent > /dev/null; then
	sudo netfilter-persistent save
fi

chmod +x backup.sh atualizar.sh conta.sh
linha="0 3 * * * $(pwd)/backup.sh >> $(pwd)/backups/backup.log 2>&1"
mkdir -p backups
chmod 700 backups
( crontab -l 2> /dev/null | grep -v 'orcamix.*backup.sh' || true; echo "$linha" ) | crontab -

echo
echo "Pronto. Saia e entre de novo no SSH (para o grupo docker valer),"
echo "copie .env.exemplo para .env, preencha e rode: docker compose up -d --build"
