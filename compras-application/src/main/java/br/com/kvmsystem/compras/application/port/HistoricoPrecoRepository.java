package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.historico.HistoricoPreco;
import br.com.kvmsystem.compras.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Optional;

/** Preços praticados. Nunca sai da máquina do cliente. */
public interface HistoricoPrecoRepository {

    /** O preço da compra mais recente deste item com este fornecedor. */
    Optional<BigDecimal> findUltimoPreco(ItemId item, FornecedorId fornecedor);

    void save(HistoricoPreco preco);
}
