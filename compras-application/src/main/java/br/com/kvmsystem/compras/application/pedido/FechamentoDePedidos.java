package br.com.kvmsystem.compras.application.pedido;

import br.com.kvmsystem.compras.application.cotacao.Painel;
import br.com.kvmsystem.compras.application.cotacao.PainelDeComparacao;
import br.com.kvmsystem.compras.application.erro.Erro;
import br.com.kvmsystem.compras.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.compras.application.port.CotacaoRelayClient;
import br.com.kvmsystem.compras.application.port.CotacaoRepository;
import br.com.kvmsystem.compras.application.port.FornecedorRepository;
import br.com.kvmsystem.compras.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.compras.application.port.ItemRepository;
import br.com.kvmsystem.compras.application.port.PedidoRepository;
import br.com.kvmsystem.compras.application.port.RelayIndisponivelException;
import br.com.kvmsystem.compras.application.port.TransactionRunner;
import br.com.kvmsystem.compras.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.compras.domain.cotacao.Cotacao;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.compras.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.pedido.Pedido;
import br.com.kvmsystem.compras.domain.pedido.PedidoId;
import br.com.kvmsystem.compras.domain.pedido.StatusPedido;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Passos 7 e 8 da semana: transforma as escolhas do painel em um pedido por
 * fornecedor e monta a mensagem que o usuário confere e envia pelo WhatsApp.
 */
public final class FechamentoDePedidos {

    private static final System.Logger LOG = System.getLogger(FechamentoDePedidos.class.getName());

    private final CotacaoRepository cotacoes;
    private final PedidoRepository pedidos;
    private final ItemRepository itens;
    private final FornecedorRepository fornecedores;
    private final HistoricoPrecoRepository historico;
    private final PainelDeComparacao painel;
    private final CotacaoRelayClient relay;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final MensagemWhatsapp mensagens;

    public FechamentoDePedidos(CotacaoRepository cotacoes, PedidoRepository pedidos, ItemRepository itens,
                               FornecedorRepository fornecedores, HistoricoPrecoRepository historico,
                               PainelDeComparacao painel, CotacaoRelayClient relay, TransactionRunner transacao,
                               Clock relogio, MensagemWhatsapp mensagens) {
        this.cotacoes = cotacoes;
        this.pedidos = pedidos;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.historico = historico;
        this.painel = painel;
        this.relay = relay;
        this.transacao = transacao;
        this.relogio = relogio;
        this.mensagens = mensagens;
    }

    /**
     * Gera um pedido por fornecedor com as escolhas atuais e fecha a cotação.
     * Itens sem nenhuma oferta ficam de fora — o painel já os mostrava.
     * Depois avisa o Relay para apagar a rodada; se ele estiver fora, segue.
     */
    public List<PedidoId> gerarPedidos(CotacaoId id) {
        record Fechamento(List<PedidoId> pedidos, boolean foiPublicada) {
        }
        Fechamento fechamento = transacao.inTransaction(() -> {
            Cotacao cotacao = cotacoes.findById(id)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.COTACAO_NAO_ENCONTRADA, "cotação " + id));
            if (cotacao.status() == StatusCotacao.FECHADA) {
                throw new ErroDeAplicacao(Erro.COTACAO_FECHADA, "cotação " + id);
            }
            Painel atual = painel.montar(id);
            if (atual.comparacao().escolhas().isEmpty()) {
                throw new ErroDeAplicacao(Erro.NENHUM_ITEM_ESCOLHIDO, "cotação " + id);
            }
            List<Pedido> novos = Pedido.gerar(cotacao.id(), atual.comparacao(), LocalDate.now(relogio));
            novos.forEach(pedidos::save);
            boolean foiPublicada = cotacao.status() != StatusCotacao.RASCUNHO;
            cotacao.fechar();
            cotacoes.save(cotacao);
            return new Fechamento(novos.stream().map(Pedido::id).toList(), foiPublicada);
        });

        if (fechamento.foiPublicada()) {
            try {
                relay.encerrar(id);
            } catch (RelayIndisponivelException e) {
                LOG.log(System.Logger.Level.WARNING,
                        "Relay indisponível ao encerrar a cotação " + id + "; os dados expiram no prazo", e);
            }
        }
        return fechamento.pedidos();
    }

    public List<Pedido> pedidosDaCotacao(CotacaoId cotacao) {
        return pedidos.findByCotacao(cotacao);
    }

    /** A mensagem do pedido, para o usuário conferir. Não muda nada. */
    public PedidoParaEnviar paraEnviar(PedidoId id) {
        Pedido pedido = carregar(id);
        Fornecedor fornecedor = fornecedores.findById(pedido.fornecedor())
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FORNECEDOR_NAO_ENCONTRADO, "fornecedor " + pedido.fornecedor()));
        Map<ItemId, Item> itensPorId = itens.findAll().stream()
                .collect(Collectors.toMap(Item::id, Function.identity()));
        String texto = mensagens.pedido(fornecedor, pedido.itens(), itensPorId);
        return new PedidoParaEnviar(pedido.id(), fornecedor.nome(), texto,
                MensagemWhatsapp.link(fornecedor.telefoneWhatsapp(), texto), pedido.total(), pedido.contemEstimativa());
    }

    /**
     * O usuário abriu a mensagem no WhatsApp. Os preços cotados do pedido
     * entram no histórico e viram a estimativa das próximas rodadas.
     */
    public void marcarEnviado(PedidoId id) {
        transacao.runInTransaction(() -> {
            Pedido pedido = carregar(id);
            if (pedido.status() != StatusPedido.RASCUNHO) {
                throw new ErroDeAplicacao(Erro.PEDIDO_JA_ENVIADO, "pedido " + id);
            }
            pedido.marcarEnviado();
            pedidos.save(pedido);
            pedido.precosPraticados().forEach(historico::save);
        });
    }

    private Pedido carregar(PedidoId id) {
        return pedidos.findById(id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.PEDIDO_NAO_ENCONTRADO, "pedido " + id));
    }
}
