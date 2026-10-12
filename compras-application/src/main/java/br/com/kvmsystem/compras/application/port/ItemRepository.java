package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.item.ItemId;

import java.util.List;
import java.util.Optional;

/** Itens cadastrados. Não existe delete: item sai de uso com {@code desativar()}. */
public interface ItemRepository {

    Optional<Item> findById(ItemId id);

    List<Item> findAll();

    List<Item> findByAtivoTrue();

    void save(Item item);
}
