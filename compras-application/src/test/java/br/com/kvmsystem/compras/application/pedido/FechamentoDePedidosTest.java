package br.com.kvmsystem.compras.application.pedido;

import br.com.kvmsystem.compras.application.erro.Erro;
import br.com.kvmsystem.compras.application.teste.Cenario;
import br.com.kvmsystem.compras.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.historico.HistoricoPreco;
import br.com.kvmsystem.compras.domain.pedido.Pedido;
import br.com.kvmsystem.compras.domain.pedido.PedidoId;
import br.com.kvmsystem.compras.domain.pedido.PedidoItem;
import br.com.kvmsystem.compras.domain.pedido.StatusPedido;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.compras.application.teste.Cenario.dec;
import static br.com.kvmsystem.compras.application.teste.Verificacoes.falhaCom;
import static br.com.kvmsystem.compras.domain.cotacao.RespostaItem.comPreco;
import static org.assertj.core.api.Assertions.assertThat;

class FechamentoDePedidosTest {

    private final Cenario c = new Cenario().comCatalogo();

    private CotacaoId rodadaRespondidaSoPeloAtacado() {
        CotacaoId cotacao = c.rodada.preparar(
                c.contagemFechada(Map.of(c.arroz, "13", c.tomate, "7.7")), Cenario.PRAZO).cotacao();
        c.rodada.publicar(cotacao);
        c.relay.fornecedorResponde(cotacao, c.atacado, c.relogio.instant(),
                comPreco(c.arroz, dec("5.00")), comPreco(c.tomate, dec("45.00")));
        c.rodada.sincronizar(cotacao);
        return cotacao;
    }

    @Test
    void naoGeraPedidoDuasVezes() {
        CotacaoId cotacao = rodadaRespondidaSoPeloAtacado();
        c.fechamento.gerarPedidos(cotacao);

        falhaCom(Erro.COTACAO_FECHADA, () -> c.fechamento.gerarPedidos(cotacao));
        assertThat(c.fechamento.pedidosDaCotacao(cotacao)).hasSize(1);
    }

    @Test
    void relayForaDoArNaoImpedeOPedido() {
        CotacaoId cotacao = rodadaRespondidaSoPeloAtacado();
        c.relay.foraDoAr = true;

        List<PedidoId> pedidos = c.fechamento.gerarPedidos(cotacao);

        assertThat(pedidos).hasSize(1);
        assertThat(c.relay.encerradas).isEmpty();
        assertThat(c.rodada.emAndamento()).isEmpty();
    }

    @Test
    void semInternetDaParaFazerPedidoManualPeloUltimoPreco() {
        c.banco.historico.save(new HistoricoPreco(c.tomate, c.hortifruti, dec("50.00"), LocalDate.of(2026, 10, 4)));
        c.relay.foraDoAr = true;
        CotacaoId cotacao = c.rodada.preparar(c.contagemFechada(Map.of(c.tomate, "7.7")), Cenario.PRAZO).cotacao();

        List<PedidoId> pedidos = c.fechamento.gerarPedidos(cotacao);

        Pedido pedido = c.banco.pedidos.findById(pedidos.getFirst()).orElseThrow();
        assertThat(pedido.fornecedor()).isEqualTo(c.hortifruti);
        assertThat(pedido.itens()).extracting(PedidoItem::origem).containsExactly(OrigemPreco.ESTIMADO);
        assertThat(c.fechamento.paraEnviar(pedido.id()).contemEstimativa()).isTrue();
    }

    @Test
    void semRespostaESemHistoricoNaoHaPedido() {
        CotacaoId cotacao = c.rodada.preparar(c.contagemFechada(Map.of(c.tomate, "7.7")), Cenario.PRAZO).cotacao();

        falhaCom(Erro.NENHUM_ITEM_ESCOLHIDO, () -> c.fechamento.gerarPedidos(cotacao));
        assertThat(c.rodada.emAndamento()).contains(cotacao);
    }

    @Test
    void precoEstimadoNaoEntraNoHistorico() {
        c.banco.historico.save(new HistoricoPreco(c.tomate, c.hortifruti, dec("50.00"), LocalDate.of(2026, 10, 4)));
        CotacaoId cotacao = c.rodada.preparar(c.contagemFechada(Map.of(c.tomate, "7.7")), Cenario.PRAZO).cotacao();
        PedidoId pedido = c.fechamento.gerarPedidos(cotacao).getFirst();

        c.fechamento.marcarEnviado(pedido);

        assertThat(c.banco.historico.todos()).hasSize(1);
        assertThat(c.banco.pedidos.findById(pedido).orElseThrow().status()).isEqualTo(StatusPedido.ENVIADO);
    }

    @Test
    void naoEnviaODuasVezes() {
        PedidoId pedido = c.fechamento.gerarPedidos(rodadaRespondidaSoPeloAtacado()).getFirst();
        c.fechamento.marcarEnviado(pedido);

        falhaCom(Erro.PEDIDO_JA_ENVIADO, () -> c.fechamento.marcarEnviado(pedido));
        assertThat(c.banco.historico.todos()).hasSize(2);
    }

    @Test
    void conferirOPedidoNaoMudaNada() {
        PedidoId pedido = c.fechamento.gerarPedidos(rodadaRespondidaSoPeloAtacado()).getFirst();

        PedidoParaEnviar paraEnviar = c.fechamento.paraEnviar(pedido);

        assertThat(paraEnviar.texto()).isEqualTo("""
                Olá, Atacado Bom Preço! Aqui é do Restaurante do João.
                Segue nosso pedido:
                • 10 kg Arroz agulhinha
                • 4 cx Tomate
                Pode confirmar, por favor?""");
        assertThat(paraEnviar.total()).isEqualTo(dec("230.00"));
        assertThat(c.banco.pedidos.findById(pedido).orElseThrow().status()).isEqualTo(StatusPedido.RASCUNHO);
        assertThat(c.banco.historico.todos()).isEmpty();
    }
}
