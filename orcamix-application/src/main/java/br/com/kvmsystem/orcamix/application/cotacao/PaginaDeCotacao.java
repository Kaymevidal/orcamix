package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.application.cotacao.CotacaoParaResponder.ItemParaCotar;
import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.NoEstabelecimento;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.cotacao.RespostaItem;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A página que o fornecedor abre pelo link do WhatsApp, sem cadastro e sem
 * login: vê só os itens dele, preenche preço ou "não tenho" e envia. Pode
 * corrigir e enviar de novo até o prazo. O restaurante vem do token.
 */
public final class PaginaDeCotacao {

    private final CotacaoRepository cotacoes;
    private final ItemRepository itens;
    private final FornecedorRepository fornecedores;
    private final EstabelecimentoRepository estabelecimentos;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final RegistroDeAtividades registro;

    public PaginaDeCotacao(CotacaoRepository cotacoes, ItemRepository itens, FornecedorRepository fornecedores,
                           EstabelecimentoRepository estabelecimentos, TransactionRunner transacao, Clock relogio,
                           RegistroDeAtividades registro) {
        this.cotacoes = cotacoes;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.estabelecimentos = estabelecimentos;
        this.transacao = transacao;
        this.relogio = relogio;
        this.registro = registro;
    }

    public CotacaoParaResponder abrir(String token) {
        NoEstabelecimento<Cotacao> encontrada = carregar(token);
        EstabelecimentoId estabelecimento = encontrada.estabelecimento();
        Cotacao cotacao = encontrada.valor();
        CotacaoFornecedor parte = cotacao.fornecedorPorToken(token).orElseThrow();
        Fornecedor fornecedor = fornecedores.findById(estabelecimento, parte.fornecedor()).orElseThrow();
        Estabelecimento restaurante = estabelecimentos.findById(estabelecimento).orElseThrow();
        Map<ItemId, Item> itensPorId = itens.findAll(estabelecimento).stream()
                .collect(Collectors.toMap(Item::id, Function.identity()));

        List<ItemParaCotar> itensParaCotar = parte.itens().stream()
                .map(cotacaoItem -> {
                    Item item = itensPorId.get(cotacaoItem.item());
                    return new ItemParaCotar(item.id(), item.descricao(), item.unidade(),
                            cotacaoItem.quantidadeSolicitada(), cotacaoItem.situacao(),
                            cotacaoItem.precoUnitario(), cotacaoItem.observacao());
                })
                .toList();
        return new CotacaoParaResponder(restaurante.nome(), fornecedor.nome(), cotacao.prazoLimite(),
                restaurante.fuso(), cotacao.recebendoRespostas(relogio.instant()), itensParaCotar);
    }

    /**
     * Grava a resposta. Item em branco fica sem resposta; "não tenho" vira
     * indisponível; preço precisa ser maior que zero. Envio novo substitui o
     * anterior nos itens que vierem preenchidos.
     */
    public void responder(String token, List<PrecoInformado> precos) {
        for (PrecoInformado preco : precos) {
            if (!preco.naoTenho() && preco.preco() != null && preco.preco().signum() <= 0) {
                throw new ErroDeAplicacao(Erro.PRECO_INVALIDO, "item " + preco.item() + ": " + preco.preco());
            }
        }
        List<RespostaItem> respostas = precos.stream()
                .filter(preco -> !preco.emBranco())
                .map(preco -> preco.naoTenho()
                        ? new RespostaItem(preco.item(), false, null, preco.observacao())
                        : new RespostaItem(preco.item(), true, preco.preco(), preco.observacao()))
                .toList();

        transacao.runInTransaction(() -> {
            NoEstabelecimento<Cotacao> encontrada = carregar(token);
            Cotacao cotacao = encontrada.valor();
            Instant agora = relogio.instant();
            if (cotacao.status() == StatusCotacao.FECHADA) {
                throw new ErroDeAplicacao(Erro.LINK_ENCERRADO, "cotação " + cotacao.id() + " fechada");
            }
            if (!cotacao.recebendoRespostas(agora)) {
                throw new ErroDeAplicacao(Erro.PRAZO_ENCERRADO, "prazo " + cotacao.prazoLimite() + ", agora " + agora);
            }
            CotacaoFornecedor parte = cotacao.fornecedorPorToken(token).orElseThrow();
            ErroDeAplicacao.validando(() -> cotacao.registrarResposta(parte.fornecedor(), respostas, agora));
            cotacoes.save(encontrada.estabelecimento(), cotacao);
            Fornecedor fornecedor = fornecedores.findById(encontrada.estabelecimento(), parte.fornecedor())
                    .orElseThrow();
            long comPreco = respostas.stream().filter(RespostaItem::disponivel).count();
            long naoTem = respostas.size() - comPreco;
            long emBranco = Math.max(0, parte.itens().size() - respostas.size());
            registro.por(encontrada.estabelecimento(), Autor.fornecedor(fornecedor.id(), fornecedor.nome()),
                    TipoDeAtividade.COTACAO_RESPONDIDA,
                    Detalhe.contagem(comPreco, "item com preço", "itens com preço") + ", "
                            + Detalhe.contagem(naoTem, "sem estoque", "sem estoque")
                            + (emBranco > 0 ? ", " + Detalhe.contagem(emBranco, "em branco", "em branco") : ""));
        });
    }

    private NoEstabelecimento<Cotacao> carregar(String token) {
        if (token == null || token.isBlank()) {
            throw new ErroDeAplicacao(Erro.LINK_INVALIDO, "token vazio");
        }
        return cotacoes.findByToken(token)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.LINK_INVALIDO, "token desconhecido"));
    }
}
