package br.com.kvmsystem.compras.application.cadastro;

import br.com.kvmsystem.compras.application.erro.Erro;
import br.com.kvmsystem.compras.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.compras.application.port.FornecedorItemRepository;
import br.com.kvmsystem.compras.application.port.FornecedorRepository;
import br.com.kvmsystem.compras.application.port.ItemRepository;
import br.com.kvmsystem.compras.application.port.TransactionRunner;
import br.com.kvmsystem.compras.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.item.ItemId;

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
    public FornecedorId cadastrar(String nome, String telefoneWhatsapp, String email, String observacoes) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        Fornecedor fornecedor = ErroDeAplicacao.validando(() ->
                new Fornecedor(FornecedorId.novo(), nome, telefone, email, observacoes, true));
        transacao.runInTransaction(() -> fornecedores.save(fornecedor));
        return fornecedor.id();
    }

    public void alterar(FornecedorId id, String nome, String telefoneWhatsapp, String email, String observacoes) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(id);
            ErroDeAplicacao.validando(() -> {
                fornecedor.alterarNome(nome);
                fornecedor.alterarTelefoneWhatsapp(telefone);
                fornecedor.alterarEmail(email);
                fornecedor.alterarObservacoes(observacoes);
            });
            fornecedores.save(fornecedor);
        });
    }

    public void desativar(FornecedorId id) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(id);
            fornecedor.desativar();
            fornecedores.save(fornecedor);
        });
    }

    public void reativar(FornecedorId id) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(id);
            fornecedor.reativar();
            fornecedores.save(fornecedor);
        });
    }

    public List<Fornecedor> listarAtivos() {
        return fornecedores.findByAtivoTrue().stream()
                .sorted(Comparator.comparing(Fornecedor::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Diz que o fornecedor vende o item. Vincular de novo atualiza código e embalagem.
     *
     * @param embalagemMinima na unidade do item: saco de 5 kg → 5; caixa avulsa → 1
     */
    public void vincularItem(FornecedorId fornecedorId, ItemId itemId, String codigoNoFornecedor,
                             BigDecimal embalagemMinima) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(fornecedorId);
            if (!fornecedor.ativo()) {
                throw new ErroDeAplicacao(Erro.FORNECEDOR_INATIVO, fornecedor.nome());
            }
            Item item = itens.findById(itemId)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + itemId));
            if (!item.ativo()) {
                throw new ErroDeAplicacao(Erro.ITEM_INATIVO, item.descricao());
            }
            FornecedorItem vinculo = ErroDeAplicacao.validando(() ->
                    new FornecedorItem(fornecedorId, itemId, codigoNoFornecedor, embalagemMinima));
            catalogo.save(vinculo);
        });
    }

    public void desvincularItem(FornecedorId fornecedor, ItemId item) {
        transacao.runInTransaction(() -> catalogo.delete(fornecedor, item));
    }

    public List<FornecedorItem> itensDoFornecedor(FornecedorId fornecedor) {
        return catalogo.findByFornecedor(fornecedor);
    }

    private Fornecedor carregar(FornecedorId id) {
        return fornecedores.findById(id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FORNECEDOR_NAO_ENCONTRADO, "fornecedor " + id));
    }
}
