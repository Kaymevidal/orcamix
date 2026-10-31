package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;

/**
 * Qual conta de fornecedor está logada agora. Quem implementa é a camada web,
 * a partir da sessão.
 *
 * <p>É a porta separada de {@link SessaoAtual} de propósito: quem entra é
 * restaurante <em>ou</em> fornecedor, nunca os dois. Uma sessão só com
 * "perfil" dentro deixaria uma consulta errada vazar dado de um lado para o
 * outro; portas diferentes fazem o compilador cobrar isso.
 */
public interface SessaoDoFornecedor {

    /**
     * @throws IllegalStateException se não há fornecedor logado — é bug, nunca
     *                               caminho do produto
     */
    ContaDeFornecedorId fornecedorLogado();
}
