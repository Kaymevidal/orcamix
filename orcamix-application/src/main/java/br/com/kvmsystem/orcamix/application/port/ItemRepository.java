package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.util.List;
import java.util.Optional;

/** Itens cadastrados. Não existe delete: item sai de uso com {@code desativar()}. */
public interface ItemRepository {

    Optional<Item> findById(EstabelecimentoId estabelecimento, ItemId id);

    List<Item> findAll(EstabelecimentoId estabelecimento);

    List<Item> findByAtivoTrue(EstabelecimentoId estabelecimento);

    void save(EstabelecimentoId estabelecimento, Item item);
}
