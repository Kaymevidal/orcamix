#!/bin/sh
# Liga o deploy automático: cada push no main do GitHub vai ao ar em poucos minutos.
# Rodar uma vez no servidor, de dentro de deploy/, depois de clonar o repositório
# pelo GitHub (o servidor precisa do .git para puxar).
#
# Precisa de uma chave de deploy só de leitura:
#   ssh-keygen -t ed25519 -N '' -f ~/.ssh/orcamix-github -C orcamix-servidor
#   cat ~/.ssh/orcamix-github.pub    # GitHub > repositório > Settings > Deploy keys (sem escrita)
set -eu
cd "$(dirname "$0")"

if [ ! -d ../.git ]; then
	echo "Este diretório não é um clone do GitHub (falta o .git). Clone o repositório primeiro." >&2
	exit 1
fi

git fetch --quiet origin main || {
	echo "Não consegui buscar o GitHub. Confira a chave de deploy (ver o topo deste arquivo)." >&2
	exit 1
}

chmod +x deploy-automatico.sh atualizar.sh backup.sh
mkdir -p backups
chmod 700 backups
linha="*/2 * * * * $(pwd)/deploy-automatico.sh >> $(pwd)/backups/deploy.log 2>&1"
( crontab -l 2> /dev/null | grep -v 'deploy-automatico.sh' || true; echo "$linha" ) | crontab -

echo "Deploy automático ligado: o servidor confere o GitHub de 2 em 2 minutos."
echo "Acompanhe com: tail -f $(pwd)/backups/deploy.log"
