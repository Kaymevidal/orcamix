#!/bin/sh
# Põe no ar a versão do GitHub. Backup primeiro: se ele falhar, nada é atualizado.
set -eu
cd "$(dirname "$0")"

if [ -n "$(docker compose ps -q --status running banco)" ]; then
	./backup.sh
fi

git pull --ff-only
docker compose up -d --build
docker image prune -f > /dev/null
docker compose ps
