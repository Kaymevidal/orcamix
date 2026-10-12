package br.com.kvmsystem.compras.domain.necessidade;

import br.com.kvmsystem.compras.domain.Validacoes;
import br.com.kvmsystem.compras.domain.item.Item;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Quanto falta de um item para cobrir a semana, antes do arredondamento pela
 * embalagem — que depende de qual fornecedor vai atender.
 */
public record Necessidade(Item item, BigDecimal estoqueContado, BigDecimal quantidade) {

    public Necessidade {
        Objects.requireNonNull(item, "item é obrigatório");
        Validacoes.exigirNaoNegativo(estoqueContado, "estoqueContado");
        Validacoes.exigirPositivo(quantidade, "quantidade");
    }
}
