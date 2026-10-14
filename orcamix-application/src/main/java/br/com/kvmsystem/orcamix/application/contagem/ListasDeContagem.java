package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.EnderecosPublicos;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.GeradorDeToken;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * O lado do responsável na contagem dividida: manda uma lista de itens para
 * cada funcionário, revisa o que voltou e aceita ou pede recontagem.
 * Aceitando, as quantidades entram na contagem.
 */
public final class ListasDeContagem {

    private final ContagemRepository contagens;
    private final ItemRepository itens;
    private final FuncionarioRepository funcionarios;
    private final GeradorDeToken tokens;
    private final EnderecosPublicos enderecos;
    private final TransactionRunner transacao;
    private final MensagemWhatsapp mensagens;
    private final RegistroDeAtividades registro;

    public ListasDeContagem(ContagemRepository contagens, ItemRepository itens, FuncionarioRepository funcionarios,
                            GeradorDeToken tokens, EnderecosPublicos enderecos, TransactionRunner transacao,
                            MensagemWhatsapp mensagens, RegistroDeAtividades registro) {
        this.contagens = contagens;
        this.itens = itens;
        this.funcionarios = funcionarios;
        this.tokens = tokens;
        this.enderecos = enderecos;
        this.transacao = transacao;
        this.mensagens = mensagens;
        this.registro = registro;
    }

    /**
     * Cria a lista do funcionário e devolve o link do WhatsApp para o
     * responsável enviar. Cada item só pode estar na lista de uma pessoa.
     */
    public ListaParaRevisar enviarLista(EstabelecimentoId estabelecimento, ContagemId contagemId,
                                        FuncionarioId funcionarioId, List<ItemId> itensDaLista) {
        List<ItemId> selecionados = List.copyOf(new LinkedHashSet<>(itensDaLista));
        if (selecionados.isEmpty()) {
            throw new ErroDeAplicacao(Erro.LISTA_VAZIA, null);
        }
        return transacao.inTransaction(() -> {
            Contagem contagem = carregarAberta(estabelecimento, contagemId);
            Funcionario funcionario = funcionarios.findById(estabelecimento, funcionarioId).orElseThrow(() ->
                    new ErroDeAplicacao(Erro.FUNCIONARIO_NAO_ENCONTRADO, "funcionário " + funcionarioId));
            if (!funcionario.ativo()) {
                throw new ErroDeAplicacao(Erro.FUNCIONARIO_INATIVO, funcionario.nome());
            }
            Map<ItemId, Item> itensPorId = itensPorId(estabelecimento);
            for (ItemId itemId : selecionados) {
                Item item = itensPorId.get(itemId);
                if (item == null) {
                    throw new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + itemId);
                }
                if (!item.ativo()) {
                    throw new ErroDeAplicacao(Erro.ITEM_INATIVO, item.descricao());
                }
            }
            List<ItemId> emOutraLista = contagem.itensEmOutraLista(selecionados);
            if (!emOutraLista.isEmpty()) {
                throw new ErroDeAplicacao(Erro.ITEM_EM_OUTRA_LISTA, emOutraLista.stream()
                        .map(item -> itensPorId.get(item).descricao())
                        .collect(Collectors.joining(", ")));
            }
            ListaDeContagem lista = contagem.enviarLista(funcionarioId, selecionados, tokens.novo());
            contagens.save(estabelecimento, contagem);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.LISTA_CRIADA, "Lista de " + funcionario.nome()
                    + " com " + Detalhe.contagem(selecionados.size(), "item", "itens"));
            return paraRevisar(lista, funcionario, itensPorId);
        });
    }

    /** As listas da contagem, para a tela de revisão. */
    public List<ListaParaRevisar> listas(EstabelecimentoId estabelecimento, ContagemId contagemId) {
        Contagem contagem = carregar(estabelecimento, contagemId);
        Map<ItemId, Item> itensPorId = itensPorId(estabelecimento);
        Map<FuncionarioId, Funcionario> funcionariosPorId = funcionarios.findAll(estabelecimento).stream()
                .collect(Collectors.toMap(Funcionario::id, Function.identity()));
        return contagem.listas().stream()
                .map(lista -> paraRevisar(lista, funcionariosPorId.get(lista.funcionario()), itensPorId))
                .toList();
    }

    /** As quantidades da lista entram na contagem, por cima do que houver. */
    public void aceitar(EstabelecimentoId estabelecimento, ContagemId contagemId, ListaDeContagemId listaId) {
        transacao.runInTransaction(() -> {
            Contagem contagem = carregarAberta(estabelecimento, contagemId);
            exigirRecebida(contagem, listaId);
            ListaDeContagem lista = contagem.lista(listaId).orElseThrow();
            contagem.aceitarLista(listaId);
            contagens.save(estabelecimento, contagem);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.LISTA_ACEITA, "Lista de "
                    + nomeDo(estabelecimento, lista.funcionario()) + ": "
                    + Detalhe.contagem(lista.quantidadesInformadas().size(), "quantidade entrou",
                    "quantidades entraram") + " na contagem");
        });
    }

    /**
     * O funcionário conta de novo. A lista volta vazia com um link novo — o
     * antigo deixa de valer — e o responsável recebe a mensagem para reenviar.
     */
    public ListaParaRevisar pedirRecontagem(EstabelecimentoId estabelecimento, ContagemId contagemId,
                                            ListaDeContagemId listaId) {
        return transacao.inTransaction(() -> {
            Contagem contagem = carregarAberta(estabelecimento, contagemId);
            exigirRecebida(contagem, listaId);
            ListaDeContagem lista = contagem.pedirRecontagem(listaId, tokens.novo());
            contagens.save(estabelecimento, contagem);
            Funcionario funcionario = funcionarios.findById(estabelecimento, lista.funcionario()).orElseThrow();
            registro.peloUsuario(estabelecimento, TipoDeAtividade.RECONTAGEM_PEDIDA, "Lista de " + funcionario.nome()
                    + ": o link anterior foi encerrado e um novo foi gerado");
            return paraRevisar(lista, funcionario, itensPorId(estabelecimento));
        });
    }

    private static void exigirRecebida(Contagem contagem, ListaDeContagemId listaId) {
        ListaDeContagem lista = contagem.lista(listaId)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.LISTA_NAO_ENCONTRADA, "lista " + listaId));
        if (lista.status() == StatusListaDeContagem.ACEITA) {
            throw new ErroDeAplicacao(Erro.LISTA_JA_ACEITA, "lista " + listaId);
        }
        if (!lista.aguardandoRevisao()) {
            throw new ErroDeAplicacao(Erro.LISTA_NAO_RECEBIDA, "lista " + listaId + " (" + lista.status() + ")");
        }
    }

    private ListaParaRevisar paraRevisar(ListaDeContagem lista, Funcionario funcionario, Map<ItemId, Item> itensPorId) {
        Map<ItemId, BigDecimal> informadas = lista.quantidadesInformadas();
        List<ListaParaRevisar.Linha> linhas = lista.itens().stream()
                .map(item -> new ListaParaRevisar.Linha(itensPorId.get(item), informadas.get(item)))
                .toList();
        URI link = enderecos.paginaDeContagem(lista.token());
        String texto = mensagens.conviteContagem(funcionario, link, lista.itens().size());
        return new ListaParaRevisar(lista.id(), funcionario.nome(), lista.status(), lista.recebidaEm(), linhas,
                MensagemWhatsapp.link(funcionario.telefoneWhatsapp(), texto));
    }

    private String nomeDo(EstabelecimentoId estabelecimento, FuncionarioId funcionario) {
        return funcionarios.findById(estabelecimento, funcionario).map(Funcionario::nome).orElse("funcionário");
    }

    private Map<ItemId, Item> itensPorId(EstabelecimentoId estabelecimento) {
        return itens.findAll(estabelecimento).stream().collect(Collectors.toMap(Item::id, Function.identity()));
    }

    private Contagem carregarAberta(EstabelecimentoId estabelecimento, ContagemId id) {
        Contagem contagem = carregar(estabelecimento, id);
        if (!contagem.aberta()) {
            throw new ErroDeAplicacao(Erro.CONTAGEM_FECHADA, "contagem " + id);
        }
        return contagem;
    }

    private Contagem carregar(EstabelecimentoId estabelecimento, ContagemId id) {
        return contagens.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTAGEM_NAO_ENCONTRADA, "contagem " + id));
    }
}
