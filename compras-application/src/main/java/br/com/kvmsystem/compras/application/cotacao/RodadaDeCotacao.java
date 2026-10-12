package br.com.kvmsystem.compras.application.cotacao;

import br.com.kvmsystem.compras.application.erro.Erro;
import br.com.kvmsystem.compras.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.compras.application.port.ContagemRepository;
import br.com.kvmsystem.compras.application.port.CotacaoParaPublicar;
import br.com.kvmsystem.compras.application.port.CotacaoParaPublicar.FornecedorParaCotar;
import br.com.kvmsystem.compras.application.port.CotacaoParaPublicar.ItemParaCotar;
import br.com.kvmsystem.compras.application.port.CotacaoRelayClient;
import br.com.kvmsystem.compras.application.port.CotacaoRepository;
import br.com.kvmsystem.compras.application.port.FornecedorItemRepository;
import br.com.kvmsystem.compras.application.port.FornecedorRepository;
import br.com.kvmsystem.compras.application.port.ItemRepository;
import br.com.kvmsystem.compras.application.port.RelayIndisponivelException;
import br.com.kvmsystem.compras.application.port.RespostaFornecedor;
import br.com.kvmsystem.compras.application.port.TransactionRunner;
import br.com.kvmsystem.compras.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.compras.domain.contagem.Contagem;
import br.com.kvmsystem.compras.domain.contagem.ContagemId;
import br.com.kvmsystem.compras.domain.cotacao.Cotacao;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.cotacao.MontagemCotacao;
import br.com.kvmsystem.compras.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.compras.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.necessidade.CalculoNecessidade;
import br.com.kvmsystem.compras.domain.necessidade.ResultadoNecessidade;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Passos 2 a 5 da semana: calcula a necessidade, monta a rodada por
 * fornecedor, publica no Relay, entrega os links e busca as respostas.
 *
 * <p>Nenhuma transação do banco fica aberta durante uma chamada ao Relay.
 */
public final class RodadaDeCotacao {

    private static final System.Logger LOG = System.getLogger(RodadaDeCotacao.class.getName());

    private final ContagemRepository contagens;
    private final ItemRepository itens;
    private final FornecedorRepository fornecedores;
    private final FornecedorItemRepository catalogo;
    private final CotacaoRepository cotacoes;
    private final CotacaoRelayClient relay;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final MensagemWhatsapp mensagens;

    public RodadaDeCotacao(ContagemRepository contagens, ItemRepository itens, FornecedorRepository fornecedores,
                           FornecedorItemRepository catalogo, CotacaoRepository cotacoes, CotacaoRelayClient relay,
                           TransactionRunner transacao, Clock relogio, MensagemWhatsapp mensagens) {
        this.contagens = contagens;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.catalogo = catalogo;
        this.cotacoes = cotacoes;
        this.relay = relay;
        this.transacao = transacao;
        this.relogio = relogio;
        this.mensagens = mensagens;
    }

    /** Monta a rodada a partir de uma contagem fechada. Fica em rascunho até {@link #publicar}. */
    public RodadaPreparada preparar(ContagemId contagemId, Instant prazoLimite) {
        return transacao.inTransaction(() -> {
            cotacoes.findEmAndamento().ifPresent(atual -> {
                throw new ErroDeAplicacao(Erro.COTACAO_EM_ANDAMENTO, "cotação " + atual.id());
            });
            Contagem contagem = contagens.findById(contagemId)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTAGEM_NAO_ENCONTRADA, "contagem " + contagemId));
            if (contagem.aberta()) {
                throw new ErroDeAplicacao(Erro.CONTAGEM_AINDA_ABERTA, "contagem " + contagemId);
            }
            Instant agora = relogio.instant();
            if (prazoLimite == null || !prazoLimite.isAfter(agora)) {
                throw new ErroDeAplicacao(Erro.PRAZO_INVALIDO, "prazo: " + prazoLimite + ", agora: " + agora);
            }

            ResultadoNecessidade necessidade = CalculoNecessidade.calcular(itens.findAll(), contagem.estoqueContado());
            if (necessidade.aComprar().isEmpty()) {
                throw new ErroDeAplicacao(Erro.NADA_A_COTAR,
                        necessidade.quantidadeSemContagem() + " itens sem contagem");
            }
            MontagemCotacao montagem = Cotacao.montar(contagem.id(), necessidade.aComprar(), catalogoAtivo(),
                    agora, prazoLimite);
            Cotacao cotacao = montagem.cotacao().orElseThrow(() -> new ErroDeAplicacao(Erro.ITENS_SEM_FORNECEDOR,
                    montagem.itensSemFornecedor().stream().map(Item::descricao).collect(Collectors.joining(", "))));
            cotacoes.save(cotacao);

            return new RodadaPreparada(cotacao.id(), cotacao.fornecedores().size(), cotacao.itens().size(),
                    necessidade.semContagem(), montagem.itensSemFornecedor());
        });
    }

    /** Vínculos dos fornecedores ativos, por ordem alfabética do fornecedor — a ordem da cotação. */
    private List<FornecedorItem> catalogoAtivo() {
        List<Fornecedor> ativos = fornecedores.findByAtivoTrue().stream()
                .sorted(Comparator.comparing(Fornecedor::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
        Map<FornecedorId, Integer> posicao = new HashMap<>();
        for (int i = 0; i < ativos.size(); i++) {
            posicao.put(ativos.get(i).id(), i);
        }
        return catalogo.findAll().stream()
                .filter(vinculo -> posicao.containsKey(vinculo.fornecedor()))
                .sorted(Comparator.comparingInt(vinculo -> posicao.get(vinculo.fornecedor())))
                .toList();
    }

    /**
     * Publica a rodada no Relay e devolve os links de cada fornecedor. Se o
     * Relay estiver fora, a cotação continua em rascunho e dá para tentar de novo.
     */
    public List<ConviteDeCotacao> publicar(CotacaoId id) {
        Cotacao cotacao = carregar(id);
        if (cotacao.status() == StatusCotacao.FECHADA) {
            throw new ErroDeAplicacao(Erro.COTACAO_FECHADA, "cotação " + id);
        }
        if (cotacao.status() != StatusCotacao.RASCUNHO) {
            throw new ErroDeAplicacao(Erro.COTACAO_JA_ENVIADA, "cotação " + id);
        }

        Map<FornecedorId, String> tokens;
        try {
            tokens = relay.publicar(paraPublicar(cotacao));
        } catch (RelayIndisponivelException e) {
            throw new ErroDeAplicacao(Erro.RELAY_INDISPONIVEL, e.getMessage(), e);
        }

        transacao.runInTransaction(() -> {
            Cotacao atual = carregar(id);
            atual.registrarEnvio(tokens);
            cotacoes.save(atual);
        });
        return convites(id);
    }

    private CotacaoParaPublicar paraPublicar(Cotacao cotacao) {
        Map<ItemId, Item> itensPorId = porId(itens.findAll(), Item::id);
        Map<FornecedorId, Fornecedor> fornecedoresPorId = porId(fornecedores.findAll(), Fornecedor::id);
        List<FornecedorParaCotar> partes = cotacao.fornecedores().stream()
                .map(parte -> {
                    Fornecedor fornecedor = fornecedoresPorId.get(parte.fornecedor());
                    List<ItemParaCotar> itensDaParte = parte.itens().stream()
                            .map(cotacaoItem -> {
                                Item item = itensPorId.get(cotacaoItem.item());
                                return new ItemParaCotar(item.id(), item.descricao(), item.unidade(),
                                        cotacaoItem.quantidadeSolicitada());
                            })
                            .toList();
                    return new FornecedorParaCotar(fornecedor.id(), fornecedor.nome(),
                            fornecedor.telefoneWhatsapp(), itensDaParte);
                })
                .toList();
        return new CotacaoParaPublicar(cotacao.id(), cotacao.prazoLimite(), partes);
    }

    /** Os links de uma cotação já enviada — para reenviar a quem não recebeu ou não respondeu. */
    public List<ConviteDeCotacao> convites(CotacaoId id) {
        Cotacao cotacao = carregar(id);
        if (cotacao.status() == StatusCotacao.RASCUNHO) {
            throw new ErroDeAplicacao(Erro.COTACAO_NAO_ENVIADA, "cotação " + id);
        }
        Map<FornecedorId, Fornecedor> fornecedoresPorId = porId(fornecedores.findAll(), Fornecedor::id);
        return cotacao.fornecedores().stream()
                .map(parte -> {
                    Fornecedor fornecedor = fornecedoresPorId.get(parte.fornecedor());
                    URI link = relay.linkPublico(parte.token().orElseThrow());
                    String texto = mensagens.convite(fornecedor, link, parte.itens().size(), cotacao.prazoLimite());
                    return new ConviteDeCotacao(fornecedor.id(), fornecedor.nome(), link,
                            MensagemWhatsapp.link(fornecedor.telefoneWhatsapp(), texto), parte.respondeu());
                })
                .toList();
    }

    /**
     * Busca as respostas no Relay. Chamado a cada 60 segundos enquanto a
     * rodada está aberta, e pelo botão "Atualizar agora". Nunca lança por
     * Relay fora do ar.
     */
    public ResultadoSincronizacao sincronizar(CotacaoId id) {
        Cotacao cotacao = carregar(id);
        if (cotacao.status() == StatusCotacao.RASCUNHO || cotacao.status() == StatusCotacao.FECHADA) {
            return semMudanca(cotacao, true);
        }

        List<RespostaFornecedor> respostas;
        try {
            respostas = relay.buscarRespostas(id);
        } catch (RelayIndisponivelException e) {
            LOG.log(System.Logger.Level.WARNING, "Relay indisponível ao buscar respostas da cotação " + id, e);
            return semMudanca(cotacao, false);
        }

        return transacao.inTransaction(() -> {
            Cotacao atual = carregar(id);
            if (atual.status() == StatusCotacao.FECHADA) {
                return semMudanca(atual, true);
            }
            int novas = 0;
            for (RespostaFornecedor resposta : respostas) {
                Optional<Instant> anterior = atual.fornecedor(resposta.fornecedor())
                        .flatMap(CotacaoFornecedor::respondidaEm);
                if (anterior.isPresent() && !resposta.respondidaEm().isAfter(anterior.get())) {
                    continue;
                }
                atual.registrarResposta(resposta.fornecedor(), resposta.itens(), resposta.respondidaEm());
                novas++;
            }
            if (novas > 0) {
                cotacoes.save(atual);
            }
            return new ResultadoSincronizacao(true, novas, atual.quantidadeQueResponderam(),
                    atual.fornecedores().size());
        });
    }

    /** A cotação que ainda não virou pedido. O atualizador do programa espera ela fechar. */
    public Optional<CotacaoId> emAndamento() {
        return cotacoes.findEmAndamento().map(Cotacao::id);
    }

    private static ResultadoSincronizacao semMudanca(Cotacao cotacao, boolean relayDisponivel) {
        return new ResultadoSincronizacao(relayDisponivel, 0, cotacao.quantidadeQueResponderam(),
                cotacao.fornecedores().size());
    }

    private Cotacao carregar(CotacaoId id) {
        return cotacoes.findById(id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.COTACAO_NAO_ENCONTRADA, "cotação " + id));
    }

    private static <K, V> Map<K, V> porId(List<V> valores, Function<V, K> id) {
        return valores.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}
