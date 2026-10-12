package br.com.kvmsystem.compras.domain.fornecedor;

import br.com.kvmsystem.compras.domain.Validacoes;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.necessidade.CalculoNecessidade;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Diz que um fornecedor vende um item, e em qual embalagem.
 * Define quem recebe quais itens na rodada de cotação.
 *
 * @param embalagemMinima menor quantidade vendável, na unidade do item
 *                        (ex.: item em KG vendido em saco de 5 → 5; item em CX → 1)
 */
public record FornecedorItem(FornecedorId fornecedor, ItemId item,
                             String codigoNoFornecedor, BigDecimal embalagemMinima) {

    public FornecedorItem {
        Objects.requireNonNull(fornecedor, "fornecedor é obrigatório");
        Objects.requireNonNull(item, "item é obrigatório");
        codigoNoFornecedor = Validacoes.textoOpcional(codigoNoFornecedor);
        Validacoes.exigirPositivo(embalagemMinima, "embalagemMinima");
    }

    /** Quantidade a pedir a este fornecedor: a necessidade subindo até o múltiplo da embalagem. */
    public BigDecimal quantidadeParaPedir(BigDecimal necessidade) {
        return CalculoNecessidade.arredondarParaEmbalagem(necessidade, embalagemMinima);
    }
}
