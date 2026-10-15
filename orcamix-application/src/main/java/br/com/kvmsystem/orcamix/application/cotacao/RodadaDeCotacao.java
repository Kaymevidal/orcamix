package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.EnderecosPublicos;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.GeradorDeToken;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.MontagemCotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.RespostaItem;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.necessidade.CalculoNecessidade;
import br.com.kvmsystem.orcamix.domain.necessidade.ResultadoNecessidade;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Passos 2 a 4 da semana: calcula a necessidade, monta a rodada por
 * fornecedor e gera um link para cada um, pronto para o WhatsApp. As respostas
 * chegam pela {@link PaginaDeCotacao}.
 */
public final class RodadaDeCotacao {

    private final ContagemRepository contagens;
    private final ItemRepository itens;
    private final FornecedorRepository fornecedores;
    private final FornecedorItemRepository catalogo;
    private final CotacaoRepository cotacoes;
    private final EstabelecimentoRepository estabelecimentos;
    private final GeradorDeToken tokens;
    private final EnderecosPublicos enderecos;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final MensagemWhatsapp mensagens;
    private final RegistroDeAtividades registro;

    public RodadaDeCotacao(ContagemRepository contagens, ItemRepository itens, FornecedorRepository fornecedores,
                           FornecedorItemRepository catalogo, CotacaoRepository cotacoes,
                           EstabelecimentoRepository estabelecimentos, GeradorDeToken tokens,
                           EnderecosPublicos enderecos, TransactionRunner transacao, Clock relogio,
                           MensagemWhatsapp mensagens, RegistroDeAtividades registro) {
        this.contagens = contagens;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.catalogo = catalogo;
        this.cotacoes = cotacoes;
        this.estabelecimentos = estabelecimentos;
        this.tokens = tokens;
        this.enderecos = enderecos;
        this.transacao = transacao;
        this.relogio = relogio;
        this.mensagens = mensagens;
        this.registro = registro;
    }

    /** Monta a rodada a partir de uma contagem fechada. Fica em rascunho até {@link #enviar}. */
    public RodadaPreparada preparar(EstabelecimentoId estabelecimento, ContagemId contagemId, Instant prazoLimite) {
        return transacao.inTransaction(() -> {
            cotacoes.findEmAndamento(estabelecimento).ifPresent(atual -> {
                throw new ErroDeAplicacao(Erro.COTACAO_EM_ANDAMENTO, "cotação " + atual.id());
            });
            Contagem contagem = contagens.findById(estabelecimento, contagemId)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTAGEM_NAO_ENCONTRADA, "contagem " + contagemId));
            if (contagem.aberta()) {
                throw new ErroDeAplicacao(Erro.CONTAGEM_AINDA_ABERTA, "contagem " + contagemId);
            }
            Instant agora = relogio.instant();
            exigirPrazoFuturo(prazoLimite, agora);

            ResultadoNecessidade necessidade = CalculoNecessidade.calcular(
                    itens.findAll(estabelecimento), contagem.estoqueContado());
            if (necessidade.aComprar().isEmpty()) {
                throw new ErroDeAplicacao(Erro.NADA_A_COTAR,
                        necessidade.quantidadeSemContagem() + " itens sem contagem");
            }
            MontagemCotacao montagem = Cotacao.montar(contagem.id(), necessidade.aComprar(),
                    catalogoAtivo(estabelecimento), agora, prazoLimite);
            Cotacao cotacao = montagem.cotacao().orElseThrow(() -> new ErroDeAplicacao(Erro.ITENS_SEM_FORNECEDOR,
                    montagem.itensSemFornecedor().stream().map(Item::descricao).collect(Collectors.joining(", "))));
            cotacoes.save(estabelecimento, cotacao);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.COTACAO_PREPARADA,
                    Detalhe.contagem(cotacao.itens().size(), "item", "itens") + " para "
                            + Detalhe.contagem(cotacao.fornecedores().size(), "fornecedor", "fornecedores")
                            + ", prazo " + Detalhe.dataEHora(prazoLimite, carregarRestaurante(estabelecimento).fuso()));

            return new RodadaPreparada(cotacao.id(), cotacao.fornecedores().size(), cotacao.itens().size(),
                    necessidade.semContagem(), montagem.itensSemFornecedor());
        });
    }

    /** Vínculos dos fornecedores ativos, por ordem alfabética do fornecedor — a ordem da cotação. */
    private List<FornecedorItem> catalogoAtivo(EstabelecimentoId estabelecimento) {
        List<Fornecedor> ativos = fornecedores.findByAtivoTrue(estabelecimento).stream()
                .sorted(Comparator.comparing(Fornecedor::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
        Map<FornecedorId, Integer> posicao = new HashMap<>();
        for (int i = 0; i < ativos.size(); i++) {
            posicao.put(ativos.get(i).id(), i);
        }
        return catalogo.findAll(estabelecimento).stream()
                .filter(vinculo -> posicao.containsKey(vinculo.fornecedor()))
                .sorted(Comparator.comparingInt(vinculo -> posicao.get(vinculo.fornecedor())))
                .toList();
    }

    /**
     * Gera o link de cada fornecedor e devolve as mensagens do WhatsApp para o
     * responsável enviar. A partir daqui as páginas aceitam resposta até o prazo.
     */
    public List<ConviteDeCotacao> enviar(EstabelecimentoId estabelecimento, CotacaoId id) {
        return transacao.inTransaction(() -> {
            Cotacao cotacao = carregar(estabelecimento, id);
            exigirEmAndamento(cotacao);
            if (cotacao.status() != StatusCotacao.RASCUNHO) {
                throw new ErroDeAplicacao(Erro.COTACAO_JA_ENVIADA, "cotação " + id);
            }
            exigirPrazoFuturo(cotacao.prazoLimite(), relogio.instant());
            Map<FornecedorId, String> tokensPorFornecedor = cotacao.fornecedores().stream()
                    .collect(Collectors.toMap(CotacaoFornecedor::fornecedor, parte -> tokens.novo()));
            cotacao.registrarEnvio(tokensPorFornecedor);
            cotacoes.save(estabelecimento, cotacao);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.COTACAO_ENVIADA, "Links gerados para "
                    + Detalhe.contagem(tokensPorFornecedor.size(), "fornecedor", "fornecedores"));
            return convites(estabelecimento, cotacao);
        });
    }

    /** Os links de uma cotação já enviada — para reenviar a quem não recebeu ou não respondeu. */
    public List<ConviteDeCotacao> convites(EstabelecimentoId estabelecimento, CotacaoId id) {
        Cotacao cotacao = carregar(estabelecimento, id);
        if (cotacao.status() == StatusCotacao.RASCUNHO) {
            throw new ErroDeAplicacao(Erro.COTACAO_NAO_ENVIADA, "cotação " + id);
        }
        return convites(estabelecimento, cotacao);
    }

    private Estabelecimento carregarRestaurante(EstabelecimentoId estabelecimento) {
        return estabelecimentos.findById(estabelecimento).orElseThrow(() ->
                new ErroDeAplicacao(Erro.ESTABELECIMENTO_NAO_ENCONTRADO, "estabelecimento " + estabelecimento));
    }

    private List<ConviteDeCotacao> convites(EstabelecimentoId estabelecimento, Cotacao cotacao) {
        Estabelecimento restaurante = carregarRestaurante(estabelecimento);
        Map<FornecedorId, Fornecedor> fornecedoresPorId = fornecedores.findAll(estabelecimento).stream()
                .collect(Collectors.toMap(Fornecedor::id, Function.identity()));
        return cotacao.fornecedores().stream()
                .map(parte -> {
                    Fornecedor fornecedor = fornecedoresPorId.get(parte.fornecedor());
                    URI link = enderecos.paginaDeCotacao(parte.token().orElseThrow());
                    String texto = mensagens.conviteCotacao(restaurante, fornecedor, link, parte.itens().size(),
                            cotacao.prazoLimite());
                    return new ConviteDeCotacao(fornecedor.id(), fornecedor.nome(), link,
                            MensagemWhatsapp.link(fornecedor.telefoneWhatsapp(), texto), parte.respondeu());
                })
                .toList();
    }

    /** A cotação do restaurante que ainda não virou pedido. */
    public Optional<CotacaoId> emAndamento(EstabelecimentoId estabelecimento) {
        return cotacoes.findEmAndamento(estabelecimento).map(Cotacao::id);
    }

    /**
     * Desiste da rodada sem gerar pedido — ninguém respondeu, a contagem
     * estava errada. Os links dos fornecedores fecham na hora, e a contagem
     * pode ser cotada de novo (ou reaberta para corrigir).
     */
    public void cancelar(EstabelecimentoId estabelecimento, CotacaoId id) {
        transacao.runInTransaction(() -> {
            Cotacao cotacao = carregar(estabelecimento, id);
            exigirEmAndamento(cotacao);
            cotacao.cancelar();
            cotacoes.save(estabelecimento, cotacao);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.COTACAO_CANCELADA,
                    Detalhe.contagem(cotacao.quantidadeQueResponderam(), "fornecedor tinha respondido",
                            "fornecedores tinham respondido") + " de " + cotacao.fornecedores().size());
        });
    }

    /** Muda o prazo: os links voltam a aceitar resposta até o novo prazo, mesmo que o antigo já tenha passado. */
    public void prorrogar(EstabelecimentoId estabelecimento, CotacaoId id, Instant novoPrazo) {
        transacao.runInTransaction(() -> {
            Instant agora = relogio.instant();
            exigirPrazoFuturo(novoPrazo, agora);
            Cotacao cotacao = carregar(estabelecimento, id);
            exigirEmAndamento(cotacao);
            Instant anterior = cotacao.prazoLimite();
            cotacao.prorrogar(novoPrazo, agora);
            cotacoes.save(estabelecimento, cotacao);
            ZoneId fuso = carregarRestaurante(estabelecimento).fuso();
            registro.peloUsuario(estabelecimento, TipoDeAtividade.PRAZO_PRORROGADO,
                    Detalhe.dataEHora(anterior, fuso) + " → " + Detalhe.dataEHora(novoPrazo, fuso));
        });
    }

    /** O formulário de preços de um fornecedor, para o restaurante lançar o que ele respondeu por fora. */
    public CotacaoParaResponder paraLancar(EstabelecimentoId estabelecimento, CotacaoId id,
                                          FornecedorId fornecedorId) {
        Cotacao cotacao = carregar(estabelecimento, id);
        exigirEmAndamento(cotacao);
        CotacaoFornecedor parte = parteDe(cotacao, fornecedorId);
        Fornecedor fornecedor = fornecedores.findById(estabelecimento, fornecedorId).orElseThrow(() ->
                new ErroDeAplicacao(Erro.FORNECEDOR_NAO_ENCONTRADO, "fornecedor " + fornecedorId));
        return CotacaoParaResponder.de(carregarRestaurante(estabelecimento), fornecedor, cotacao, parte,
                itens.findAll(estabelecimento));
    }

    /**
     * O fornecedor respondeu pelo WhatsApp ou por telefone, e o restaurante
     * lança os preços por ele. Vale depois do prazo (que só fecha o link) e com
     * a cotação ainda sem links.
     */
    public void lancarPrecos(EstabelecimentoId estabelecimento, CotacaoId id, FornecedorId fornecedorId,
                             List<PrecoInformado> precos) {
        List<RespostaItem> respostas = PrecoInformado.respostas(precos);
        transacao.runInTransaction(() -> {
            Cotacao cotacao = carregar(estabelecimento, id);
            exigirEmAndamento(cotacao);
            parteDe(cotacao, fornecedorId);
            ErroDeAplicacao.validando(() -> cotacao.lancarResposta(fornecedorId, respostas, relogio.instant()));
            cotacoes.save(estabelecimento, cotacao);
            String nome = fornecedores.findById(estabelecimento, fornecedorId).map(Fornecedor::nome)
                    .orElse("Fornecedor");
            long comPreco = respostas.stream().filter(RespostaItem::disponivel).count();
            registro.peloUsuario(estabelecimento, TipoDeAtividade.PRECOS_LANCADOS, nome + ": "
                    + Detalhe.contagem(comPreco, "item com preço", "itens com preço") + ", "
                    + Detalhe.contagem(respostas.size() - comPreco, "sem estoque", "sem estoque"));
        });
    }

    /** Fechada (virou pedido) ou cancelada, a cotação não muda mais. */
    public static void exigirEmAndamento(Cotacao cotacao) {
        if (cotacao.status() == StatusCotacao.FECHADA) {
            throw new ErroDeAplicacao(Erro.COTACAO_FECHADA, "cotação " + cotacao.id());
        }
        if (cotacao.status() == StatusCotacao.CANCELADA) {
            throw new ErroDeAplicacao(Erro.COTACAO_CANCELADA, "cotação " + cotacao.id());
        }
    }

    private static CotacaoFornecedor parteDe(Cotacao cotacao, FornecedorId fornecedor) {
        return cotacao.fornecedor(fornecedor).orElseThrow(() -> new ErroDeAplicacao(
                Erro.FORNECEDOR_FORA_DA_COTACAO, "fornecedor " + fornecedor + ", cotação " + cotacao.id()));
    }

    private static void exigirPrazoFuturo(Instant prazoLimite, Instant agora) {
        if (prazoLimite == null || !prazoLimite.isAfter(agora)) {
            throw new ErroDeAplicacao(Erro.PRAZO_INVALIDO, "prazo: " + prazoLimite + ", agora: " + agora);
        }
    }

    private Cotacao carregar(EstabelecimentoId estabelecimento, CotacaoId id) {
        return cotacoes.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.COTACAO_NAO_ENCONTRADA, "cotação " + id));
    }
}
