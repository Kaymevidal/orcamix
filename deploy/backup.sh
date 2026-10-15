#!/bin/sh
# Cópia do banco (pg_dump) em deploy/backups, guardando os últimos 14 dias.
# O cron roda todo dia às 3h; o atualizar.sh roda antes de toda atualização,
# porque a migration do Flyway mexe no banco na subida da versão nova.
#
# Opcionais, no .env:
#   ORCAMIX_BACKUP_REMOTO  destino do rclone (ex.: r2-cripto:orcamix) para a cópia
#                          fora da VM — se a VM sumir, o backup não some junto
#   ORCAMIX_ALERTA_BACKUP  endereço de ping do healthchecks.io: avisa por e-mail
#                          quando o backup falha ou quando deixa de rodar
#
# Uso: ./backup.sh          backup local, cópia remota e alerta
#      ./backup.sh local    só o backup local (o atualizar.sh usa este)
set -eu
cd "$(dirname "$0")"
umask 077

configuracao() {
	[ -f .env ] && sed -n "s/^$1=//p" .env | tail -n 1 | tr -d '\r"' || true
}
remoto=$(configuracao ORCAMIX_BACKUP_REMOTO)
alerta=$(configuracao ORCAMIX_ALERTA_BACKUP)
[ "${1:-}" = local ] && remoto="" && alerta=""

mkdir -p backups
arquivo="backups/orcamix-$(date +%Y%m%d-%H%M%S).dump"

terminar() {
	situacao=$?
	rm -f "$arquivo.parcial"
	if [ -n "$alerta" ]; then
		if [ "$situacao" -eq 0 ]; then
			curl -fsS -m 10 --retry 3 "$alerta" > /dev/null || true
		else
			curl -fsS -m 10 --retry 3 "$alerta/fail" > /dev/null || true
		fi
	fi
}
trap terminar EXIT

docker compose exec -T banco pg_dump -U orcamix -d orcamix --format=custom > "$arquivo.parcial"
mv "$arquivo.parcial" "$arquivo"
find backups -name 'orcamix-*.dump' -mtime +14 -delete
echo "$(date '+%Y-%m-%d %H:%M') backup feito: $arquivo ($(du -h "$arquivo" | cut -f1))"

if [ -n "$remoto" ]; then
	rclone copy "$arquivo" "$remoto"
	rclone delete --min-age 30d "$remoto"
	echo "$(date '+%Y-%m-%d %H:%M') cópia fora da VM: $remoto"
fi
