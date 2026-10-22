#!/bin/sh
# Deploy automático: a cada execução (cron, de 2 em 2 minutos), vê se o main do
# GitHub tem commit novo. Se tem, roda atualizar.sh (backup, build, volta para a
# versão anterior se a nova não ficar saudável).
#
# O servidor puxa do GitHub, em vez de o GitHub entrar no servidor: assim a porta 22
# continua aberta só para o IP do Kayo.
#
# Se uma atualização falhar, o atualizar.sh volta a imagem anterior, mas o código do
# servidor já está no commit novo: o próximo push que corrigir o problema sobe sozinho.
# O resultado de cada tentativa fica em backups/deploy.log.
set -eu
cd "$(dirname "$0")"

# uma atualização por vez: o build demora mais que o intervalo do cron
exec 9> /tmp/orcamix-deploy.lock
flock -n 9 || exit 0

git fetch --quiet origin main
atual=$(git rev-parse HEAD)
novo=$(git rev-parse origin/main)
[ "$atual" = "$novo" ] && exit 0

echo "$(date -Is) commit novo $novo (estava em $atual): atualizando"
if ./atualizar.sh; then
	echo "$(date -Is) atualização concluída"
else
	echo "$(date -Is) ATUALIZAÇÃO FALHOU: ver docker compose logs --tail 200 app" >&2
	exit 1
fi
