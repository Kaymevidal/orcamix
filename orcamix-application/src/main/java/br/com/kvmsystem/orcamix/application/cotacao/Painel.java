package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.domain.comparacao.ResultadoComparacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Tudo o que a tela de comparação precisa: a comparação com os totais, e os
 * nomes de itens e fornecedores para exibir.
 *
 * @param prazoLimite       até quando os fornecedores podem responder
 * @param trocasDescartadas itens em que o usuário tinha trocado o fornecedor, mas
 *                          ele deixou de ter preço (respondeu de novo como indisponível).
 *                          Voltaram para a sugestão e a tela deve avisar
 */
public record Painel(CotacaoId cotacao, StatusCotacao status, Instant prazoLimite, int fornecedoresQueResponderam,
                     int totalFornecedores,
                     ResultadoComparacao comparacao, Map<ItemId, Item> itens,
                     Map<FornecedorId, Fornecedor> fornecedores, List<ItemId> trocasDescartadas) {

    public Painel {
        itens = Map.copyOf(itens);
        fornecedores = Map.copyOf(fornecedores);
        trocasDescartadas = List.copyOf(trocasDescartadas);
    }
}
