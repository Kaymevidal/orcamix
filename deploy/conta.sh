#!/bin/sh
# Contas de restaurante no MVP (sem cadastro público: nós criamos e redefinimos):
#   ./conta.sh criar "Restaurante do João" "João" joao@restaurante.com.br
#   ./conta.sh redefinir-senha joao@restaurante.com.br
# A senha é pedida no terminal e vai por variável de ambiente, nunca por argumento.
set -eu
cd "$(dirname "$0")"

uso() {
	echo "uso: $0 criar \"Nome do restaurante\" \"Nome da pessoa\" email"
	echo "     $0 redefinir-senha email"
	exit 1
}

case "${1:-}" in
	criar) [ $# -eq 4 ] || uso ;;
	redefinir-senha) [ $# -eq 2 ] || uso ;;
	*) uso ;;
esac

trap 'stty echo 2> /dev/null || true' EXIT
printf 'Senha (mínimo 8 caracteres): '
stty -echo
read -r ORCAMIX_ADMIN_SENHA
stty echo
echo
export ORCAMIX_ADMIN_SENHA

if [ "$1" = criar ]; then
	docker compose run --rm -e ORCAMIX_ADMIN_SENHA app \
		--orcamix.admin.comando=criar-conta \
		"--orcamix.admin.restaurante=$2" "--orcamix.admin.nome=$3" "--orcamix.admin.email=$4"
else
	docker compose run --rm -e ORCAMIX_ADMIN_SENHA app \
		--orcamix.admin.comando=redefinir-senha "--orcamix.admin.email=$2"
fi
