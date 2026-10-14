package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/** Cadastro de fornecedores e de quais itens cada um vende. Fornecedor nunca é apagado, só desativado. */
public final class CadastroDeFornecedores {

    private final FornecedorRepository fornecedores;
    private final ItemRepository itens;
    private final FornecedorItemRepository catalogo;
    private final TransactionRunner transacao;

    public CadastroDeFornecedores(FornecedorRepository fornecedores, ItemRepository itens,
                                  FornecedorItemRepository catalogo, TransactionRunner transacao) {
        this.fornecedores = fornecedores;
        this.itens = itens;
        this.catalogo = catalogo;
        this.transacao = transacao;
    }

    /** @param telefoneWhatsapp como o usuário digitou; "(15) 99999-8888" vira "+5515999998888" */
    public FornecedorId cadastrar(EstabelecimentoId estabelecimento, String nome, String telefoneWhatsapp,
                                  String email, String observacoes) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        Fornecedor fornecedor = ErroDeAplicacao.validando(() ->
                new Fornecedor(FornecedorId.novo(), nome, telefone, email, observacoes, true));
        transacao.runInTransaction(() -> fornecedores.save(estabelecimento, fornecedor));
        return fornecedor.id();
    }

    public void alterar(EstabelecimentoId estabelecimento, FornecedorId id, String nome, String telefoneWhatsapp,
                        String email, String observacoes) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(estabelecimento, id);
            ErroDeAplicacao.validando(() -> {
                fornecedor.alterarNome(nome);
                fornecedor.alterarTelefoneWhatsapp(telefone);
                fornecedor.alterarEmail(email);
                fornecedor.alterarObservacoes(observacoes);
            });
            fornecedores.save(estabelecimento, fornecedor);
        });
    }

    public void desativar(EstabelecimentoId estabelecimento, FornecedorId id) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(estabelecimento, id);
            fornecedor.desativar();
            fornecedores.save(estabelecimento, fornecedor);
        });
    }

    public void reativar(EstabelecimentoId estabelecimento, FornecedorId id) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(estabelecimento, id);
            fornecedor.reativar();
            fornecedores.save(estabelecimento, fornecedor);
        });
    }

    /** Todos os fornecedores, inclusive os desativados, por ordem alfabética — para a tela de cadastro. */
    public List<Fornecedor> listarTodos(EstabelecimentoId estabelecimento) {
        return fornecedores.findAll(estabelecimento).stream()
                .sorted(Comparator.comparing(Fornecedor::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Fornecedor> listarAtivos(EstabelecimentoId estabelecimento) {
        return fornecedores.findByAtivoTrue(estabelecimento).stream()
                .sorted(Comparator.comparing(Fornecedor::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Diz que o fornecedor vende o item. Vincular de novo atualiza código e embalagem.
     *
     * @param embalagemMinima na unidade do item: saco de 5 kg → 5; caixa avulsa → 1
     */
    public void vincularItem(EstabelecimentoId estabelecimento, FornecedorId fornecedorId, ItemId itemId,
                             String codigoNoFornecedor, BigDecimal embalagemMinima) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(estabelecimento, fornecedorId);
            if (!fornecedor.ativo()) {
                throw new ErroDeAplicacao(Erro.FORNECEDOR_INATIVO, fornecedor.nome());
            }
            Item item = itens.findById(estabelecimento, itemId)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + itemId));
            if (!item.ativo()) {
                throw new ErroDeAplicacao(Erro.ITEM_INATIVO, item.descricao());
            }
            FornecedorItem vinculo = ErroDeAplicacao.validando(() ->
                    new FornecedorItem(fornecedorId, itemId, codigoNoFornecedor, embalagemMinima));
            catalogo.save(estabelecimento, vinculo);
        });
    }

    public void desvincularItem(EstabelecimentoId estabelecimento, FornecedorId fornecedor, ItemId item) {
        transacao.runInTransaction(() -> catalogo.delete(estabelecimento, fornecedor, item));
    }

    public List<FornecedorItem> itensDoFornecedor(EstabelecimentoId estabelecimento, FornecedorId fornecedor) {
        return catalogo.findByFornecedor(estabelecimento, fornecedor);
    }

    private Fornecedor carregar(EstabelecimentoId estabelecimento, FornecedorId id) {
        return fornecedores.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FORNECEDOR_NAO_ENCONTRADO, "fornecedor " + id));
    }
}
