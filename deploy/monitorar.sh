#!/bin/sh
# Alerta de queda: a cada minuto (cron) testa o site pela internet, passando pelo HTTPS
# e pelo proxy, e avisa o healthchecks.io. Quando o site para de responder, os avisos
# param de chegar e o healthchecks.io manda e-mail. Assim também avisa quando a VM inteira
# cai, coisa que um script dentro da própria VM nunca conseguiria dizer.
#
# Opcional, no .env:
#   ORCAMIX_ALERTA_SITE  endereço de ping de um check do healthchecks.io com período de
#                        1 minuto e tolerância de 5 minutos (https://hc-ping.com/...).
#                        Sem ele, este script não faz nada.
set -eu
cd "$(dirname "$0")"

configuracao() {
	[ -f .env ] && sed -n "s/^$1=//p" .env | tail -n 1 | tr -d '\r"' || true
}
dominio=$(configuracao ORCAMIX_DOMINIO)
alerta=$(configuracao ORCAMIX_ALERTA_SITE)
[ -n "$alerta" ] && [ -n "$dominio" ] || exit 0

if curl -fsS -m 15 -o /dev/null "https://$dominio/saude"; then
	curl -fsS -m 10 --retry 2 "$alerta" > /dev/null || true
else
	curl -fsS -m 10 --retry 2 "$alerta/fail" > /dev/null || true
fi
