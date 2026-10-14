package br.com.kvmsystem.orcamix.application.pedido;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.cotacao.Painel;
import br.com.kvmsystem.orcamix.application.cotacao.PainelDeComparacao;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.PedidoRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import br.com.kvmsystem.orcamix.domain.pedido.StatusPedido;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Passos 7 e 8 da semana: transforma as escolhas do painel em um pedido por
 * fornecedor e monta a mensagem que o usuário confere e envia pelo WhatsApp.
 */
public final class FechamentoDePedidos {

    private final CotacaoRepository cotacoes;
    private final PedidoRepository pedidos;
    private final ItemRepository itens;
    private final FornecedorRepository fornecedores;
    private final HistoricoPrecoRepository historico;
    private final EstabelecimentoRepository estabelecimentos;
    private final PainelDeComparacao painel;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final MensagemWhatsapp mensagens;
    private final RegistroDeAtividades registro;

    public FechamentoDePedidos(CotacaoRepository cotacoes, PedidoRepository pedidos, ItemRepository itens,
                               FornecedorRepository fornecedores, HistoricoPrecoRepository historico,
                               EstabelecimentoRepository estabelecimentos, PainelDeComparacao painel,
                               TransactionRunner transacao, Clock relogio, MensagemWhatsapp mensagens,
                               RegistroDeAtividades registro) {
        this.cotacoes = cotacoes;
        this.pedidos = pedidos;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.historico = historico;
        this.estabelecimentos = estabelecimentos;
        this.painel = painel;
        this.transacao = transacao;
        this.relogio = relogio;
        this.mensagens = mensagens;
        this.registro = registro;
    }

    /**
     * Gera um pedido por fornecedor com as escolhas atuais e fecha a cotação —
     * os links dos fornecedores deixam de aceitar resposta. Itens sem nenhuma
     * oferta ficam de fora; o painel já os mostrava.
     */
    public List<PedidoId> gerarPedidos(EstabelecimentoId estabelecimento, CotacaoId id) {
        return transacao.inTransaction(() -> {
            Cotacao cotacao = cotacoes.findById(estabelecimento, id)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.COTACAO_NAO_ENCONTRADA, "cotação " + id));
            if (cotacao.status() == StatusCotacao.FECHADA) {
                throw new ErroDeAplicacao(Erro.COTACAO_FECHADA, "cotação " + id);
            }
            Painel atual = painel.montar(estabelecimento, id);
            if (atual.comparacao().escolhas().isEmpty()) {
                throw new ErroDeAplicacao(Erro.NENHUM_ITEM_ESCOLHIDO, "cotação " + id);
            }
            Estabelecimento restaurante = carregarRestaurante(estabelecimento);
            List<Pedido> novos = Pedido.gerar(cotacao.id(), atual.comparacao(), restaurante.hoje(relogio.instant()));
            novos.forEach(pedido -> pedidos.save(estabelecimento, pedido));
            cotacao.fechar();
            cotacoes.save(estabelecimento, cotacao);
            BigDecimal total = novos.stream().map(Pedido::total).reduce(BigDecimal.ZERO, BigDecimal::add);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.PEDIDOS_GERADOS,
                    Detalhe.contagem(novos.size(), "pedido", "pedidos") + ", total " + Detalhe.dinheiro(total)
                            + "; a cotação foi encerrada e os links deixaram de aceitar resposta");
            return novos.stream().map(Pedido::id).toList();
        });
    }

    public List<Pedido> pedidosDaCotacao(EstabelecimentoId estabelecimento, CotacaoId cotacao) {
        return pedidos.findByCotacao(estabelecimento, cotacao);
    }

    /** A mensagem do pedido, para o usuário conferir. Não muda nada. */
    public PedidoParaEnviar paraEnviar(EstabelecimentoId estabelecimento, PedidoId id) {
        Pedido pedido = carregar(estabelecimento, id);
        Fornecedor fornecedor = fornecedores.findById(estabelecimento, pedido.fornecedor())
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FORNECEDOR_NAO_ENCONTRADO,
                        "fornecedor " + pedido.fornecedor()));
        Map<ItemId, Item> itensPorId = itens.findAll(estabelecimento).stream()
                .collect(Collectors.toMap(Item::id, Function.identity()));
        String texto = mensagens.pedido(carregarRestaurante(estabelecimento), fornecedor, pedido.itens(), itensPorId);
        return new PedidoParaEnviar(pedido.id(), fornecedor.nome(), texto,
                MensagemWhatsapp.link(fornecedor.telefoneWhatsapp(), texto), pedido.total(), pedido.contemEstimativa());
    }

    /**
     * O usuário abriu a mensagem no WhatsApp. Os preços cotados do pedido
     * entram no histórico e viram a estimativa das próximas rodadas.
     */
    public void marcarEnviado(EstabelecimentoId estabelecimento, PedidoId id) {
        transacao.runInTransaction(() -> {
            Pedido pedido = carregar(estabelecimento, id);
            if (pedido.status() != StatusPedido.RASCUNHO) {
                throw new ErroDeAplicacao(Erro.PEDIDO_JA_ENVIADO, "pedido " + id);
            }
            pedido.marcarEnviado();
            pedidos.save(estabelecimento, pedido);
            pedido.precosPraticados().forEach(preco -> historico.save(estabelecimento, preco));
            String fornecedor = fornecedores.findById(estabelecimento, pedido.fornecedor())
                    .map(Fornecedor::nome).orElse("fornecedor");
            registro.peloUsuario(estabelecimento, TipoDeAtividade.PEDIDO_ENVIADO,
                    "Pedido para " + fornecedor + ", " + Detalhe.dinheiro(pedido.total()));
        });
    }

    private Estabelecimento carregarRestaurante(EstabelecimentoId estabelecimento) {
        return estabelecimentos.findById(estabelecimento).orElseThrow(() ->
                new ErroDeAplicacao(Erro.ESTABELECIMENTO_NAO_ENCONTRADO, "estabelecimento " + estabelecimento));
    }

    private Pedido carregar(EstabelecimentoId estabelecimento, PedidoId id) {
        return pedidos.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.PEDIDO_NAO_ENCONTRADO, "pedido " + id));
    }
}
