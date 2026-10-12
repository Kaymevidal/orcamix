package br.com.kvmsystem.compras.application.cotacao;

import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.item.Item;

import java.util.List;

/**
 * A rodada montada, com os avisos que a tela mostra antes de enviar.
 *
 * @param itensSemContagem   ativos que não foram contados — ficaram fora ("3 itens sem contagem")
 * @param itensSemFornecedor precisam ser comprados, mas nenhum fornecedor ativo vende
 */
public record RodadaPreparada(CotacaoId cotacao, int quantidadeFornecedores, int quantidadeItens,
                              List<Item> itensSemContagem, List<Item> itensSemFornecedor) {

    public RodadaPreparada {
        itensSemContagem = List.copyOf(itensSemContagem);
        itensSemFornecedor = List.copyOf(itensSemFornecedor);
    }
}
