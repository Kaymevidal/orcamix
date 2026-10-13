package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.util.List;

/**
 * Quem vende o quê. Diferente de item e fornecedor, o vínculo pode ser apagado:
 * ele não é referenciado por histórico nem por pedido.
 */
public interface FornecedorItemRepository {

    List<FornecedorItem> findAll(EstabelecimentoId estabelecimento);

    List<FornecedorItem> findByFornecedor(EstabelecimentoId estabelecimento, FornecedorId fornecedor);

    /** Grava o vínculo; se já existir para o par fornecedor-item, substitui. */
    void save(EstabelecimentoId estabelecimento, FornecedorItem vinculo);

    void delete(EstabelecimentoId estabelecimento, FornecedorId fornecedor, ItemId item);
}
