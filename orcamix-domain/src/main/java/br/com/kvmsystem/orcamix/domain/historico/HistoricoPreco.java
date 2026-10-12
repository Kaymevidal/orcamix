package br.com.kvmsystem.orcamix.domain.historico;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Preço praticado numa compra de verdade. É dele que sai o preço estimado de
 * um fornecedor que não respondeu a cotação.
 */
public record HistoricoPreco(ItemId item, FornecedorId fornecedor, BigDecimal preco, LocalDate data) {

    public HistoricoPreco {
        Objects.requireNonNull(item, "item é obrigatório");
        Objects.requireNonNull(fornecedor, "fornecedor é obrigatório");
        Validacoes.exigirPositivo(preco, "preco");
        Objects.requireNonNull(data, "data é obrigatória");
    }
}
