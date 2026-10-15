#!/bin/sh
# Põe no ar a versão do GitHub.
# 1. Backup primeiro, sempre: a versão nova pode trazer migration, e o Flyway
#    mexe no banco na subida. Se o backup falhar, nada é atualizado.
# 2. Se a versão nova não ficar saudável em 5 minutos, volta para a anterior.
set -eu
cd "$(dirname "$0")"

docker compose up -d --wait banco
./backup.sh local
backup=$(ls -t backups/orcamix-*.dump | head -n 1)

if docker image inspect orcamix-app:atual > /dev/null 2>&1; then
	docker tag orcamix-app:atual orcamix-app:anterior
	tem_anterior=sim
else
	tem_anterior=nao
fi

git pull --ff-only
if ! docker compose up -d --build --wait --wait-timeout 300; then
	echo >&2
	echo "A versão nova não ficou saudável. Os logs: docker compose logs --tail 200 app" >&2
	if [ "$tem_anterior" = sim ]; then
		echo "Voltando para a versão anterior..." >&2
		docker tag orcamix-app:anterior orcamix-app:atual
		docker compose up -d --no-build --wait --wait-timeout 300 app proxy || true
	fi
	echo >&2
	echo "Se a versão nova chegou a rodar migration, a anterior pode não entender o banco." >&2
	echo "O backup de antes da atualização é $backup. Para restaurar:" >&2
	echo "  docker compose stop app" >&2
	echo "  docker compose exec -T banco pg_restore -U orcamix -d orcamix --clean --if-exists < $backup" >&2
	echo "  docker compose start app" >&2
	exit 1
fi

docker image prune -f > /dev/null
docker builder prune -f --filter until=168h > /dev/null
docker compose ps
