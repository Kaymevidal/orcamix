#!/bin/sh
# Cópia do banco (pg_dump) em deploy/backups, guardando os últimos 14 dias.
# O cron roda todo dia; o atualizar.sh roda antes de toda atualização, porque a
# migration do Flyway mexe no banco na subida da versão nova.
set -eu
cd "$(dirname "$0")"
umask 077

mkdir -p backups
arquivo="backups/orcamix-$(date +%Y%m%d-%H%M%S).dump"
trap 'rm -f "$arquivo.parcial"' EXIT

docker compose exec -T banco pg_dump -U orcamix -d orcamix --format=custom > "$arquivo.parcial"
mv "$arquivo.parcial" "$arquivo"
find backups -name 'orcamix-*.dump' -mtime +14 -delete

echo "$(date '+%Y-%m-%d %H:%M') backup feito: $arquivo ($(du -h "$arquivo" | cut -f1))"
