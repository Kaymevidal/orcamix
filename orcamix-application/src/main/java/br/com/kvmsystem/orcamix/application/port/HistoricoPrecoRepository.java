package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/** Preços praticados. Nunca sai da máquina do cliente. */
public interface HistoricoPrecoRepository {

    /** O preço da compra mais recente deste item com este fornecedor. */
    Optional<BigDecimal> findUltimoPreco(EstabelecimentoId estabelecimento, ItemId item, FornecedorId fornecedor);

    /** O preço da compra mais recente de cada item, de qualquer fornecedor. Item nunca comprado não aparece. */
    Map<ItemId, BigDecimal> findUltimosPrecos(EstabelecimentoId estabelecimento);

    void save(EstabelecimentoId estabelecimento, HistoricoPreco preco);
}
