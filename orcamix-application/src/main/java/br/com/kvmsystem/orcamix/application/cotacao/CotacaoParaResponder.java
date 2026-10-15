package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * O que o fornecedor vê na página da cotação — e nada além disso: só os itens
 * dele, com a quantidade pedida e o que ele já respondeu. Estoque, consumo,
 * preços de outros fornecedores e totais do restaurante não têm campo aqui: o
 * tipo é a fronteira. Pelo link, só existe enquanto a cotação recebe respostas.
 * É também o formulário do restaurante quando ele lança os preços pelo fornecedor.
 *
 * @param fuso o fuso do restaurante, para mostrar o prazo na hora dele
 */
public record CotacaoParaResponder(String nomeEstabelecimento, String nomeFornecedor, Instant prazoLimite,
                                   ZoneId fuso, List<ItemParaCotar> itens) {

    public CotacaoParaResponder {
        itens = List.copyOf(itens);
    }

    /** @param precoUnitario o que ele já respondeu; nulo se ainda não respondeu ou não tem */
    public record ItemParaCotar(ItemId item, String descricao, Unidade unidade, BigDecimal quantidade,
                                SituacaoOferta situacao, BigDecimal precoUnitario, String observacao) {
    }

    static CotacaoParaResponder de(Estabelecimento restaurante, Fornecedor fornecedor, Cotacao cotacao,
                                   CotacaoFornecedor parte, List<Item> itensDoRestaurante) {
        Map<ItemId, Item> itensPorId = itensDoRestaurante.stream()
                .collect(Collectors.toMap(Item::id, Function.identity()));
        List<ItemParaCotar> itens = parte.itens().stream()
                .map(cotacaoItem -> {
                    Item item = itensPorId.get(cotacaoItem.item());
                    return new ItemParaCotar(item.id(), item.descricao(), item.unidade(),
                            cotacaoItem.quantidadeSolicitada(), cotacaoItem.situacao(),
                            cotacaoItem.precoUnitario(), cotacaoItem.observacao());
                })
                .toList();
        return new CotacaoParaResponder(restaurante.nome(), fornecedor.nome(), cotacao.prazoLimite(),
                restaurante.fuso(), itens);
    }
}
