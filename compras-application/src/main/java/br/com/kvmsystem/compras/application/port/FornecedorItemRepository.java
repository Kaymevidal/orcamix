package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.compras.domain.item.ItemId;

import java.util.List;

/**
 * Quem vende o quê. Diferente de item e fornecedor, o vínculo pode ser apagado:
 * ele não é referenciado por histórico nem por pedido.
 */
public interface FornecedorItemRepository {

    List<FornecedorItem> findAll();

    List<FornecedorItem> findByFornecedor(FornecedorId fornecedor);

    /** Grava o vínculo; se já existir para o par fornecedor-item, substitui. */
    void save(FornecedorItem vinculo);

    void delete(FornecedorId fornecedor, ItemId item);
}
