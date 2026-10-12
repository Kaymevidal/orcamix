package br.com.kvmsystem.compras.application.cadastro;

import br.com.kvmsystem.compras.application.erro.Erro;
import br.com.kvmsystem.compras.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.compras.application.port.ItemRepository;
import br.com.kvmsystem.compras.application.port.TransactionRunner;
import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.item.Unidade;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/** Cadastro de itens. Item nunca é apagado, só desativado. */
public final class CadastroDeItens {

    private final ItemRepository itens;
    private final TransactionRunner transacao;

    public CadastroDeItens(ItemRepository itens, TransactionRunner transacao) {
        this.itens = itens;
        this.transacao = transacao;
    }

    public ItemId cadastrar(String descricao, Unidade unidade, String categoria, String localEstoque,
                            BigDecimal consumoSemanal) {
        Item item = ErroDeAplicacao.validando(() ->
                new Item(ItemId.novo(), descricao, unidade, categoria, localEstoque, consumoSemanal, true));
        transacao.runInTransaction(() -> itens.save(item));
        return item.id();
    }

    /** A unidade não muda depois do cadastro — veja {@link Item}. */
    public void alterar(ItemId id, String descricao, String categoria, String localEstoque, BigDecimal consumoSemanal) {
        transacao.runInTransaction(() -> {
            Item item = carregar(id);
            ErroDeAplicacao.validando(() -> {
                item.alterarDescricao(descricao);
                item.alterarCategoria(categoria);
                item.alterarLocalEstoque(localEstoque);
                item.alterarConsumoSemanal(consumoSemanal);
            });
            itens.save(item);
        });
    }

    public void desativar(ItemId id) {
        transacao.runInTransaction(() -> {
            Item item = carregar(id);
            item.desativar();
            itens.save(item);
        });
    }

    public void reativar(ItemId id) {
        transacao.runInTransaction(() -> {
            Item item = carregar(id);
            item.reativar();
            itens.save(item);
        });
    }

    public List<Item> listarAtivos() {
        return itens.findByAtivoTrue().stream()
                .sorted(Comparator.comparing(Item::descricao, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Item carregar(ItemId id) {
        return itens.findById(id).orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + id));
    }
}
