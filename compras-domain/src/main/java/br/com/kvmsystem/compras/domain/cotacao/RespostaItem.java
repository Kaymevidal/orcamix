package br.com.kvmsystem.compras.domain.cotacao;

import br.com.kvmsystem.compras.domain.Validacoes;
import br.com.kvmsystem.compras.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * O que o fornecedor preencheu para um item na página da cotação.
 *
 * @param precoUnitario obrigatório e positivo quando disponível; nulo quando indisponível
 */
public record RespostaItem(ItemId item, boolean disponivel, BigDecimal precoUnitario, String observacao) {

    public RespostaItem {
        Objects.requireNonNull(item, "item é obrigatório");
        if (disponivel) {
            Validacoes.exigirPositivo(precoUnitario, "precoUnitario");
        } else if (precoUnitario != null) {
            throw new IllegalArgumentException("item indisponível não tem preço");
        }
        observacao = Validacoes.textoOpcional(observacao);
    }

    public static RespostaItem comPreco(ItemId item, BigDecimal precoUnitario) {
        return new RespostaItem(item, true, precoUnitario, null);
    }

    public static RespostaItem indisponivel(ItemId item) {
        return new RespostaItem(item, false, null, null);
    }
}
