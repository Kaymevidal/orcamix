package br.com.kvmsystem.orcamix.application.pedido;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoItem;
import br.com.kvmsystem.orcamix.domain.pedido.StatusPedido;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

class FechamentoDePedidosTest {

    private final Cenario c = new Cenario().comCatalogo();

    private CotacaoId rodadaRespondidaSoPeloAtacado() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.tomate, "7.7"));
        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, "5.00"), preco(c.tomate, "45.00"));
        return cotacao;
    }

    @Test
    void naoGeraPedidoDuasVezes() {
        CotacaoId cotacao = rodadaRespondidaSoPeloAtacado();
        c.fechamento.gerarPedidos(c.restaurante, cotacao);

        falhaCom(Erro.COTACAO_FECHADA, () -> c.fechamento.gerarPedidos(c.restaurante, cotacao));
        assertThat(c.fechamento.pedidosDaCotacao(c.restaurante, cotacao)).hasSize(1);
    }

    @Test
    void pedidoDiretoPeloUltimoPrecoSemEnviarCotacao() {
        c.banco.historico.save(c.restaurante, new HistoricoPreco(c.tomate, c.hortifruti, dec("50.00"), LocalDate.of(2026, 10, 4)));
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, c.contagemFechada(Map.of(c.tomate, "7.7")), Cenario.PRAZO).cotacao();

        List<PedidoId> pedidos = c.fechamento.gerarPedidos(c.restaurante, cotacao);

        Pedido pedido = c.banco.pedidos.findById(c.restaurante, pedidos.getFirst()).orElseThrow();
        assertThat(pedido.fornecedor()).isEqualTo(c.hortifruti);
        assertThat(pedido.itens()).extracting(PedidoItem::origem).containsExactly(OrigemPreco.ESTIMADO);
        assertThat(c.fechamento.paraEnviar(c.restaurante, pedido.id()).contemEstimativa()).isTrue();
    }

    @Test
    void semRespostaESemHistoricoNaoHaPedido() {
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, c.contagemFechada(Map.of(c.tomate, "7.7")), Cenario.PRAZO).cotacao();

        falhaCom(Erro.NENHUM_ITEM_ESCOLHIDO, () -> c.fechamento.gerarPedidos(c.restaurante, cotacao));
        assertThat(c.rodada.emAndamento(c.restaurante)).contains(cotacao);
    }

    @Test
    void precoEstimadoNaoEntraNoHistorico() {
        c.banco.historico.save(c.restaurante, new HistoricoPreco(c.tomate, c.hortifruti, dec("50.00"), LocalDate.of(2026, 10, 4)));
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, c.contagemFechada(Map.of(c.tomate, "7.7")), Cenario.PRAZO).cotacao();
        PedidoId pedido = c.fechamento.gerarPedidos(c.restaurante, cotacao).getFirst();

        c.fechamento.marcarEnviado(c.restaurante, pedido);

        assertThat(c.banco.historico.todos(c.restaurante)).hasSize(1);
        assertThat(c.banco.pedidos.findById(c.restaurante, pedido).orElseThrow().status()).isEqualTo(StatusPedido.ENVIADO);
    }

    @Test
    void naoEnviaDuasVezes() {
        PedidoId pedido = c.fechamento.gerarPedidos(c.restaurante, rodadaRespondidaSoPeloAtacado()).getFirst();
        c.fechamento.marcarEnviado(c.restaurante, pedido);

        falhaCom(Erro.PEDIDO_JA_ENVIADO, () -> c.fechamento.marcarEnviado(c.restaurante, pedido));
        assertThat(c.banco.historico.todos(c.restaurante)).hasSize(2);
    }

    @Test
    void conferirOPedidoNaoMudaNada() {
        PedidoId pedido = c.fechamento.gerarPedidos(c.restaurante, rodadaRespondidaSoPeloAtacado()).getFirst();

        PedidoParaEnviar paraEnviar = c.fechamento.paraEnviar(c.restaurante, pedido);

        assertThat(paraEnviar.texto()).isEqualTo("""
                Olá, Atacado Bom Preço! Aqui é do Restaurante do João.
                Segue nosso pedido:
                • 10 kg Arroz agulhinha
                • 4 cx Tomate
                Pode confirmar, por favor?""");
        assertThat(paraEnviar.total()).isEqualTo(dec("230.00"));
        assertThat(c.banco.pedidos.findById(c.restaurante, pedido).orElseThrow().status()).isEqualTo(StatusPedido.RASCUNHO);
        assertThat(c.banco.historico.todos(c.restaurante)).isEmpty();
    }
}
