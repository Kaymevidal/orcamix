package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

/**
 * Quem está fazendo a operação do restaurante agora — o usuário logado. Quem
 * implementa é a camada web, a partir da sessão.
 */
public interface SessaoAtual {

    /**
     * @throws IllegalStateException se não há usuário logado, ou se ele é de
     *                               outro restaurante: é bug, nunca caminho do produto
     */
    Autor autorNo(EstabelecimentoId estabelecimento);
}
