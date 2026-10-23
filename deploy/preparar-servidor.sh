#!/bin/sh
# Prepara uma VM Ubuntu nova (EC2 na AWS): Docker, firewall da VM e backup
# diário às 3h. Rodar uma vez, de dentro de deploy/ no repositório clonado.
# Na AWS, o Security Group também precisa liberar 22 (SSH), 80 e 443.
set -eu
cd "$(dirname "$0")"

sudo apt-get update
sudo apt-get install -y docker.io docker-compose-v2 rclone curl
sudo usermod -aG docker "$USER"

# 2 GB de RAM: o build do Maven dentro do Docker, com o PostgreSQL de pé, precisa de folga.
if [ ! -f /swapfile ]; then
	sudo fallocate -l 2G /swapfile
	sudo chmod 600 /swapfile
	sudo mkswap /swapfile
	sudo swapon /swapfile
	echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab > /dev/null
fi

# Alguns AMIs bloqueiam 80/443 no firewall da própria VM; Security Group sozinho
# não basta nesses casos.
for porta in 80 443; do
	sudo iptables -C INPUT -p tcp --dport "$porta" -m conntrack --ctstate NEW -j ACCEPT 2> /dev/null \
		|| sudo iptables -I INPUT -p tcp --dport "$porta" -m conntrack --ctstate NEW -j ACCEPT
done
if command -v netfilter-persistent > /dev/null; then
	sudo netfilter-persistent save
fi

chmod +x backup.sh atualizar.sh conta.sh deploy-automatico.sh ativar-deploy-automatico.sh monitorar.sh
linha="0 3 * * * $(pwd)/backup.sh >> $(pwd)/backups/backup.log 2>&1"
monitor="* * * * * $(pwd)/monitorar.sh >> $(pwd)/backups/monitorar.log 2>&1"
mkdir -p backups
chmod 700 backups
( crontab -l 2> /dev/null | grep -v -e 'orcamix.*backup.sh' -e 'monitorar.sh' || true; echo "$linha"; echo "$monitor" ) | crontab -

echo
echo "Pronto. Saia e entre de novo no SSH (para o grupo docker valer),"
echo "copie .env.exemplo para .env, preencha e rode: docker compose up -d --build"
