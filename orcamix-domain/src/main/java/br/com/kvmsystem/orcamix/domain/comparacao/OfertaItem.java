package br.com.kvmsystem.orcamix.domain.comparacao;

import br.com.kvmsystem.orcamix.domain.Dinheiro;
import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

/**
 * O que um fornecedor ofereceu para um item na rodada.
 *
 * @param precoUnitario preço por unidade do item. Em {@link SituacaoOferta#COTADA} é o preço
 *                      informado; em {@link SituacaoOferta#SEM_RESPOSTA} é o último preço
 *                      praticado, ou nulo se nunca houve compra; em
 *                      {@link SituacaoOferta#INDISPONIVEL} é sempre nulo
 * @param quantidade    quantidade solicitada a este fornecedor, já arredondada pela embalagem dele
 */
public record OfertaItem(ItemId item, FornecedorId fornecedor, SituacaoOferta situacao,
                         BigDecimal precoUnitario, BigDecimal quantidade) {

    public OfertaItem {
        Objects.requireNonNull(item, "item é obrigatório");
        Objects.requireNonNull(fornecedor, "fornecedor é obrigatório");
        Objects.requireNonNull(situacao, "situacao é obrigatória");
        Validacoes.exigirPositivo(quantidade, "quantidade");
        switch (situacao) {
            case COTADA -> Validacoes.exigirPositivo(precoUnitario, "precoUnitario");
            case INDISPONIVEL -> {
                if (precoUnitario != null) {
                    throw new IllegalArgumentException("oferta indisponível não tem preço");
                }
            }
            case SEM_RESPOSTA -> {
                if (precoUnitario != null) {
                    Validacoes.exigirPositivo(precoUnitario, "precoUnitario");
                }
            }
        }
    }

    public static OfertaItem cotada(ItemId item, FornecedorId fornecedor, BigDecimal precoUnitario, BigDecimal quantidade) {
        return new OfertaItem(item, fornecedor, SituacaoOferta.COTADA, precoUnitario, quantidade);
    }

    public static OfertaItem indisponivel(ItemId item, FornecedorId fornecedor, BigDecimal quantidade) {
        return new OfertaItem(item, fornecedor, SituacaoOferta.INDISPONIVEL, null, quantidade);
    }

    /** @param ultimoPrecoPraticado nulo se nunca houve compra deste item com este fornecedor */
    public static OfertaItem semResposta(ItemId item, FornecedorId fornecedor, BigDecimal ultimoPrecoPraticado,
                                         BigDecimal quantidade) {
        return new OfertaItem(item, fornecedor, SituacaoOferta.SEM_RESPOSTA, ultimoPrecoPraticado, quantidade);
    }

    public boolean temPreco() {
        return precoUnitario != null;
    }

    /** Preço × quantidade, arredondado ao centavo. Vazio se a oferta não tem preço. */
    public Optional<BigDecimal> total() {
        return temPreco() ? Optional.of(Dinheiro.linha(precoUnitario, quantidade)) : Optional.empty();
    }
}
