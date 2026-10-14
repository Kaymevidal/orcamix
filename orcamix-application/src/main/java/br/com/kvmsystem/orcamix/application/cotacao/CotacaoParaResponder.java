package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * O que o fornecedor vê na página da cotação — e nada além disso: só os itens
 * dele, com a quantidade pedida e o que ele já respondeu. Estoque, consumo,
 * preços de outros fornecedores e totais do restaurante não têm campo aqui: o
 * tipo é a fronteira.
 *
 * @param fuso          o fuso do restaurante, para mostrar o prazo na hora dele
 * @param podeResponder falso depois do prazo ou quando a cotação já virou pedido
 */
public record CotacaoParaResponder(String nomeEstabelecimento, String nomeFornecedor, Instant prazoLimite,
                                   ZoneId fuso, boolean podeResponder, List<ItemParaCotar> itens) {

    public CotacaoParaResponder {
        itens = List.copyOf(itens);
    }

    /** @param precoUnitario o que ele já respondeu; nulo se ainda não respondeu ou não tem */
    public record ItemParaCotar(ItemId item, String descricao, Unidade unidade, BigDecimal quantidade,
                                SituacaoOferta situacao, BigDecimal precoUnitario, String observacao) {
    }
}
