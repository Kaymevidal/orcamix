package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Cadastro de fornecedores e de quais itens cada um vende. Fornecedor nunca é apagado, só desativado. */
public final class CadastroDeFornecedores {

    private final FornecedorRepository fornecedores;
    private final ItemRepository itens;
    private final FornecedorItemRepository catalogo;
    private final TransactionRunner transacao;
    private final RegistroDeAtividades registro;

    public CadastroDeFornecedores(FornecedorRepository fornecedores, ItemRepository itens,
                                  FornecedorItemRepository catalogo, TransactionRunner transacao,
                                  RegistroDeAtividades registro) {
        this.fornecedores = fornecedores;
        this.itens = itens;
        this.catalogo = catalogo;
        this.transacao = transacao;
        this.registro = registro;
    }

    /** @param telefoneWhatsapp como o usuário digitou; "(15) 99999-8888" vira "+5515999998888" */
    public FornecedorId cadastrar(EstabelecimentoId estabelecimento, String nome, String telefoneWhatsapp,
                                  String email, String observacoes) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        Fornecedor fornecedor = ErroDeAplicacao.validando(() ->
                new Fornecedor(FornecedorId.novo(), nome, telefone, email, observacoes, true));
        transacao.runInTransaction(() -> {
            fornecedores.save(estabelecimento, fornecedor);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.FORNECEDOR_CADASTRADO, fornecedor.nome());
        });
        return fornecedor.id();
    }

    public void alterar(EstabelecimentoId estabelecimento, FornecedorId id, String nome, String telefoneWhatsapp,
                        String email, String observacoes) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(estabelecimento, id);
            String nomeAntes = fornecedor.nome();
            String telefoneAntes = fornecedor.telefoneWhatsapp();
            String emailAntes = fornecedor.email();
            String observacoesAntes = fornecedor.observacoes();
            ErroDeAplicacao.validando(() -> {
                fornecedor.alterarNome(nome);
                fornecedor.alterarTelefoneWhatsapp(telefone);
                fornecedor.alterarEmail(email);
                fornecedor.alterarObservacoes(observacoes);
            });
            fornecedores.save(estabelecimento, fornecedor);
            Detalhe detalhe = Detalhe.mudancas()
                    .campo("nome", nomeAntes, fornecedor.nome())
                    .sigiloso("WhatsApp alterado", telefoneAntes, fornecedor.telefoneWhatsapp())
                    .sigiloso("e-mail alterado", emailAntes, fornecedor.email())
                    .sigiloso("observações alteradas", observacoesAntes, fornecedor.observacoes());
            if (!detalhe.nadaMudou()) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.FORNECEDOR_ALTERADO, detalhe.de(nomeAntes));
            }
        });
    }

    public void desativar(EstabelecimentoId estabelecimento, FornecedorId id) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(estabelecimento, id);
            boolean estavaAtivo = fornecedor.ativo();
            fornecedor.desativar();
            fornecedores.save(estabelecimento, fornecedor);
            if (estavaAtivo) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.FORNECEDOR_DESATIVADO, fornecedor.nome());
            }
        });
    }

    public void reativar(EstabelecimentoId estabelecimento, FornecedorId id) {
        transacao.runInTransaction(() -> {
            Fornecedor fornecedor = carregar(estabelecimento, id);
            boolean estavaAtivo = fornecedor.ativo();
            fornecedor.reativar();
            fornecedores.save(estabelecimento, fornecedor);
            if (!estavaAtivo) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.FORNECEDOR_REATIVADO, fornecedor.nome());
            }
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
            Optional<FornecedorItem> anterior = vinculoAtual(estabelecimento, fornecedorId, itemId);
            catalogo.save(estabelecimento, vinculo);

            String assunto = item.descricao() + " em " + fornecedor.nome();
            if (anterior.isEmpty()) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.ITEM_VINCULADO, assunto + " — embalagem "
                        + Detalhe.quantidade(vinculo.embalagemMinima()) + " " + item.unidade().sigla()
                        + (vinculo.codigoNoFornecedor() == null ? "" : ", código " + vinculo.codigoNoFornecedor()));
                return;
            }
            Detalhe detalhe = Detalhe.mudancas()
                    .campo("embalagem", anterior.get().embalagemMinima(), vinculo.embalagemMinima())
                    .campo("código", anterior.get().codigoNoFornecedor(), vinculo.codigoNoFornecedor());
            if (!detalhe.nadaMudou()) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.ITEM_VINCULADO, detalhe.de(assunto));
            }
        });
    }

    public void desvincularItem(EstabelecimentoId estabelecimento, FornecedorId fornecedor, ItemId item) {
        transacao.runInTransaction(() -> {
            boolean vendia = vinculoAtual(estabelecimento, fornecedor, item).isPresent();
            catalogo.delete(estabelecimento, fornecedor, item);
            if (vendia) {
                String nomeDoItem = itens.findById(estabelecimento, item).map(Item::descricao).orElse("item");
                String nomeDoFornecedor = fornecedores.findById(estabelecimento, fornecedor)
                        .map(Fornecedor::nome).orElse("fornecedor");
                registro.peloUsuario(estabelecimento, TipoDeAtividade.ITEM_DESVINCULADO,
                        nomeDoItem + " em " + nomeDoFornecedor);
            }
        });
    }

    public List<FornecedorItem> itensDoFornecedor(EstabelecimentoId estabelecimento, FornecedorId fornecedor) {
        return catalogo.findByFornecedor(estabelecimento, fornecedor);
    }

    private Optional<FornecedorItem> vinculoAtual(EstabelecimentoId estabelecimento, FornecedorId fornecedor,
                                                  ItemId item) {
        return catalogo.findByFornecedor(estabelecimento, fornecedor).stream()
                .filter(vinculo -> vinculo.item().equals(item))
                .findFirst();
    }

    private Fornecedor carregar(EstabelecimentoId estabelecimento, FornecedorId id) {
        return fornecedores.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FORNECEDOR_NAO_ENCONTRADO, "fornecedor " + id));
    }
}
