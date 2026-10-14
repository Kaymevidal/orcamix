package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/** Cadastro de itens do restaurante. Item nunca é apagado, só desativado. */
public final class CadastroDeItens {

    private final ItemRepository itens;
    private final TransactionRunner transacao;
    private final RegistroDeAtividades registro;

    public CadastroDeItens(ItemRepository itens, TransactionRunner transacao, RegistroDeAtividades registro) {
        this.itens = itens;
        this.transacao = transacao;
        this.registro = registro;
    }

    public ItemId cadastrar(EstabelecimentoId estabelecimento, String descricao, Unidade unidade, String categoria,
                            String localEstoque, BigDecimal consumoSemanal) {
        Item item = ErroDeAplicacao.validando(() ->
                new Item(ItemId.novo(), descricao, unidade, categoria, localEstoque, consumoSemanal, true));
        transacao.runInTransaction(() -> {
            itens.save(estabelecimento, item);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.ITEM_CADASTRADO,
                    item.descricao() + " (" + item.unidade().sigla() + "), consumo de "
                            + Detalhe.quantidade(item.consumoSemanal()) + " por semana");
        });
        return item.id();
    }

    /** A unidade não muda depois do cadastro — veja {@link Item}. */
    public void alterar(EstabelecimentoId estabelecimento, ItemId id, String descricao, String categoria,
                        String localEstoque, BigDecimal consumoSemanal) {
        transacao.runInTransaction(() -> {
            Item item = carregar(estabelecimento, id);
            String nomeAntes = item.descricao();
            String categoriaAntes = item.categoria();
            String localAntes = item.localEstoque();
            BigDecimal consumoAntes = item.consumoSemanal();
            ErroDeAplicacao.validando(() -> {
                item.alterarDescricao(descricao);
                item.alterarCategoria(categoria);
                item.alterarLocalEstoque(localEstoque);
                item.alterarConsumoSemanal(consumoSemanal);
            });
            itens.save(estabelecimento, item);
            Detalhe detalhe = Detalhe.mudancas()
                    .campo("nome", nomeAntes, item.descricao())
                    .campo("categoria", categoriaAntes, item.categoria())
                    .campo("local", localAntes, item.localEstoque())
                    .campo("consumo semanal", consumoAntes, item.consumoSemanal());
            if (!detalhe.nadaMudou()) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.ITEM_ALTERADO, detalhe.de(nomeAntes));
            }
        });
    }

    public void desativar(EstabelecimentoId estabelecimento, ItemId id) {
        transacao.runInTransaction(() -> {
            Item item = carregar(estabelecimento, id);
            boolean estavaAtivo = item.ativo();
            item.desativar();
            itens.save(estabelecimento, item);
            if (estavaAtivo) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.ITEM_DESATIVADO, item.descricao());
            }
        });
    }

    public void reativar(EstabelecimentoId estabelecimento, ItemId id) {
        transacao.runInTransaction(() -> {
            Item item = carregar(estabelecimento, id);
            boolean estavaAtivo = item.ativo();
            item.reativar();
            itens.save(estabelecimento, item);
            if (!estavaAtivo) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.ITEM_REATIVADO, item.descricao());
            }
        });
    }

    /** Todos os itens, inclusive os desativados, por ordem alfabética — para a tela de cadastro. */
    public List<Item> listarTodos(EstabelecimentoId estabelecimento) {
        return itens.findAll(estabelecimento).stream()
                .sorted(Comparator.comparing(Item::descricao, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Item> listarAtivos(EstabelecimentoId estabelecimento) {
        return itens.findByAtivoTrue(estabelecimento).stream()
                .sorted(Comparator.comparing(Item::descricao, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Item carregar(EstabelecimentoId estabelecimento, ItemId id) {
        return itens.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + id));
    }
}
