package br.com.kvmsystem.orcamix.application.cotacao;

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
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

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

    /**
     * Depois do prazo, ou quando a cotação vira pedido, o link fecha: não
     * mostra mais nem os itens nem o que ele respondeu. Link encaminhado no
     * WhatsApp não deve continuar abrindo.
     */
    public CotacaoParaResponder abrir(String token) {
        NoEstabelecimento<Cotacao> encontrada = carregar(token);
        EstabelecimentoId estabelecimento = encontrada.estabelecimento();
        Cotacao cotacao = encontrada.valor();
        exigirRecebendoRespostas(cotacao, relogio.instant());
        CotacaoFornecedor parte = cotacao.fornecedorPorToken(token).orElseThrow();
        Fornecedor fornecedor = fornecedores.findById(estabelecimento, parte.fornecedor()).orElseThrow();
        Estabelecimento restaurante = estabelecimentos.findById(estabelecimento).orElseThrow();
        return CotacaoParaResponder.de(restaurante, fornecedor, cotacao, parte, itens.findAll(estabelecimento));
    }

    /**
     * Grava a resposta. Item em branco fica sem resposta; "não tenho" vira
     * indisponível; preço precisa ser maior que zero. Envio novo substitui o
     * anterior nos itens que vierem preenchidos.
     */
    public void responder(String token, List<PrecoInformado> precos) {
        List<RespostaItem> respostas = PrecoInformado.respostas(precos);

        transacao.runInTransaction(() -> {
            NoEstabelecimento<Cotacao> encontrada = carregar(token);
            Cotacao cotacao = encontrada.valor();
            Instant agora = relogio.instant();
            exigirRecebendoRespostas(cotacao, agora);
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

    private static void exigirRecebendoRespostas(Cotacao cotacao, Instant agora) {
        if (!cotacao.status().emAndamento()) {
            throw new ErroDeAplicacao(Erro.LINK_ENCERRADO, "cotação " + cotacao.id() + " " + cotacao.status());
        }
        if (!cotacao.recebendoRespostas(agora)) {
            throw new ErroDeAplicacao(Erro.PRAZO_ENCERRADO, "prazo " + cotacao.prazoLimite() + ", agora " + agora);
        }
    }

    private NoEstabelecimento<Cotacao> carregar(String token) {
        if (token == null || token.isBlank()) {
            throw new ErroDeAplicacao(Erro.LINK_INVALIDO, "token vazio");
        }
        return cotacoes.findByToken(token)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.LINK_INVALIDO, "token desconhecido"));
    }
}
