package br.com.kvmsystem.orcamix.domain.pedido;

import br.com.kvmsystem.orcamix.domain.Dinheiro;
import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Um item do pedido, com o preço congelado no momento do pedido.
 *
 * @param origem se o preço foi cotado nesta rodada ou estimado pelo último preço praticado
 */
public record PedidoItem(ItemId item, BigDecimal quantidade, BigDecimal precoUnitario, OrigemPreco origem) {

    public PedidoItem {
        Objects.requireNonNull(item, "item é obrigatório");
        Validacoes.exigirPositivo(quantidade, "quantidade");
        Validacoes.exigirPositivo(precoUnitario, "precoUnitario");
        Objects.requireNonNull(origem, "origem é obrigatória");
    }

    public BigDecimal total() {
        return Dinheiro.linha(precoUnitario, quantidade);
    }
}
