package br.com.kvmsystem.compras.application;

import br.com.kvmsystem.compras.application.cotacao.ConviteDeCotacao;
import br.com.kvmsystem.compras.application.cotacao.Painel;
import br.com.kvmsystem.compras.application.cotacao.ResultadoSincronizacao;
import br.com.kvmsystem.compras.application.cotacao.RodadaPreparada;
import br.com.kvmsystem.compras.application.pedido.PedidoParaEnviar;
import br.com.kvmsystem.compras.application.port.CotacaoParaPublicar;
import br.com.kvmsystem.compras.application.port.CotacaoParaPublicar.FornecedorParaCotar;
import br.com.kvmsystem.compras.application.port.CotacaoParaPublicar.ItemParaCotar;
import br.com.kvmsystem.compras.application.teste.Cenario;
import br.com.kvmsystem.compras.domain.comparacao.Escolha;
import br.com.kvmsystem.compras.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.compras.domain.comparacao.ResumoCompra;
import br.com.kvmsystem.compras.domain.contagem.ContagemId;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.historico.HistoricoPreco;
import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.pedido.PedidoId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.compras.application.teste.Cenario.dec;
import static br.com.kvmsystem.compras.domain.cotacao.RespostaItem.comPreco;
import static br.com.kvmsystem.compras.domain.cotacao.RespostaItem.indisponivel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * A semana do restaurante de ponta a ponta, só pelos casos de uso: contagem de
 * domingo, cotação, respostas, comparação, troca por qualidade e pedido.
 */
class FluxoDaSemanaTest {

    private final Cenario c = new Cenario().comCatalogo();

    @Test
    void semanaCompleta() {
        // 1. contagem — o óleo ficou sem contar
        ContagemId contagem = c.contagemFechada(Map.of(
                c.arroz, "13", c.feijao, "4", c.tomate, "7.7", c.sal, "0"));

        // 2 e 3. necessidade e rodada por fornecedor
        RodadaPreparada rodada = c.rodada.preparar(contagem, Cenario.PRAZO);
        CotacaoId cotacao = rodada.cotacao();
        assertThat(rodada.quantidadeFornecedores()).isEqualTo(2);
        assertThat(rodada.quantidadeItens()).isEqualTo(3);
        assertThat(rodada.itensSemContagem()).extracting(Item::descricao).containsExactly("Óleo de soja");
        assertThat(rodada.itensSemFornecedor()).extracting(Item::descricao).containsExactly("Sal");

        // 4. publica e entrega um link por fornecedor, em ordem alfabética
        List<ConviteDeCotacao> convites = c.rodada.publicar(cotacao);
        assertThat(convites).extracting(ConviteDeCotacao::nomeFornecedor)
                .containsExactly("Atacado Bom Preço", "Hortifruti Silva");
        assertThat(convites.getFirst().linkCotacao()).hasToString("https://relay.teste/c/tok1");
        assertThat(convites.getFirst().linkWhatsapp().toString()).startsWith("https://wa.me/551532221100?text=");

        // o que subiu para a nuvem: itens e quantidades já na embalagem de cada um
        CotacaoParaPublicar publicada = c.relay.publicadas.getFirst();
        assertThat(publicada.prazoLimite()).isEqualTo(Cenario.PRAZO);
        assertThat(publicada.fornecedores()).extracting(FornecedorParaCotar::nome, FornecedorParaCotar::telefoneWhatsapp)
                .containsExactly(tuple("Atacado Bom Preço", "+551532221100"), tuple("Hortifruti Silva", "+5515999998888"));
        assertThat(publicada.fornecedores().getFirst().itens())
                .extracting(ItemParaCotar::descricao, i -> i.quantidade().toPlainString())
                .containsExactly(tuple("Arroz agulhinha", "10"), tuple("Feijão carioca", "6"), tuple("Tomate", "4"));
        assertThat(publicada.fornecedores().get(1).itens())
                .extracting(ItemParaCotar::descricao, i -> i.quantidade().toPlainString())
                .containsExactly(tuple("Tomate", "3"));

        // 5. os fornecedores respondem pelo celular
        c.relogio.avancar(Duration.ofHours(15));
        c.relay.fornecedorResponde(cotacao, c.atacado, c.relogio.instant(),
                comPreco(c.arroz, dec("5.00")), comPreco(c.feijao, dec("7.35")), comPreco(c.tomate, dec("45.00")));
        c.relay.fornecedorResponde(cotacao, c.hortifruti, c.relogio.instant(), comPreco(c.tomate, dec("50.00")));
        assertThat(c.rodada.sincronizar(cotacao)).isEqualTo(new ResultadoSincronizacao(true, 2, 2, 2));

        // 6. comparação: tomate vai para o atacado (menor por caixa), mas sai mais caro no total
        Painel painel = c.painel.montar(cotacao);
        assertThat(painel.comparacao().escolhas())
                .extracting(Escolha::item, Escolha::fornecedor)
                .containsExactly(tuple(c.arroz, c.atacado), tuple(c.feijao, c.atacado), tuple(c.tomate, c.atacado));
        assertThat(painel.comparacao().resumo().total()).isEqualTo(dec("274.10"));
        assertThat(painel.comparacao().economiaNoTotal(c.tomate)).hasValueSatisfying(aviso -> {
            assertThat(aviso.alternativa().fornecedor()).isEqualTo(c.hortifruti);
            assertThat(aviso.economia()).isEqualTo(dec("30.00"));
        });
        assertThat(painel.itens().get(c.tomate).descricao()).isEqualTo("Tomate");
        assertThat(painel.fornecedores().get(c.hortifruti).nome()).isEqualTo("Hortifruti Silva");

        // 7. o João troca o tomate para o hortifruti
        painel = c.painel.trocarFornecedor(cotacao, c.tomate, c.hortifruti);
        ResumoCompra resumo = painel.comparacao().resumo();
        assertThat(resumo.total()).isEqualTo(dec("244.10"));
        assertThat(resumo.diferencaParaSugestao()).isEqualTo(dec("-30.00"));
        assertThat(resumo.itensTrocados()).isEqualTo(1);

        // 8. pedidos
        List<PedidoId> pedidos = c.fechamento.gerarPedidos(cotacao);
        assertThat(pedidos).hasSize(2);
        assertThat(c.rodada.emAndamento()).isEmpty();
        assertThat(c.relay.encerradas).containsExactly(cotacao);

        PedidoParaEnviar doAtacado = c.fechamento.paraEnviar(pedidos.get(0));
        assertThat(doAtacado.nomeFornecedor()).isEqualTo("Atacado Bom Preço");
        assertThat(doAtacado.total()).isEqualTo(dec("94.10"));
        assertThat(doAtacado.texto())
                .contains("• 10 kg Arroz agulhinha", "• 6 kg Feijão carioca")
                .doesNotContain("R$", "Tomate");
        PedidoParaEnviar doHortifruti = c.fechamento.paraEnviar(pedidos.get(1));
        assertThat(doHortifruti.total()).isEqualTo(dec("150.00"));
        assertThat(doHortifruti.texto()).contains("• 3 cx Tomate");

        // o pedido saiu na segunda de manhã; os preços cotados viram histórico
        pedidos.forEach(c.fechamento::marcarEnviado);
        LocalDate segunda = LocalDate.of(2026, 10, 12);
        assertThat(c.banco.historico.todos()).containsExactlyInAnyOrder(
                new HistoricoPreco(c.arroz, c.atacado, dec("5.00"), segunda),
                new HistoricoPreco(c.feijao, c.atacado, dec("7.35"), segunda),
                new HistoricoPreco(c.tomate, c.hortifruti, dec("50.00"), segunda));
    }

    @Test
    void naSemanaSeguinteQuemNaoRespondeEntraComOUltimoPrecoPraticado() {
        semanaSimples();

        c.relogio.avancar(Duration.ofDays(7));
        ContagemId contagem = c.contagemFechada(Map.of(
                c.arroz, "13", c.feijao, "4", c.tomate, "7.7", c.oleo, "6", c.sal, "2"));
        CotacaoId cotacao = c.rodada.preparar(contagem, Cenario.PRAZO.plus(Duration.ofDays(7))).cotacao();
        c.rodada.publicar(cotacao);

        // só o atacado responde, e está sem tomate
        c.relay.fornecedorResponde(cotacao, c.atacado, c.relogio.instant(),
                comPreco(c.arroz, dec("5.20")), comPreco(c.feijao, dec("7.35")), indisponivel(c.tomate));
        c.rodada.sincronizar(cotacao);

        Painel painel = c.painel.montar(cotacao);
        assertThat(painel.comparacao().escolha(c.tomate)).hasValueSatisfying(tomate -> {
            assertThat(tomate.fornecedor()).isEqualTo(c.hortifruti);
            assertThat(tomate.origem()).isEqualTo(OrigemPreco.ESTIMADO);
            assertThat(tomate.precoUnitario()).isEqualTo(dec("50.00"));
        });
        assertThat(painel.comparacao().resumo().contemEstimativa()).isTrue();
        assertThat(painel.comparacao().resumoDoFornecedor(c.hortifruti).orElseThrow().respondeu()).isFalse();
        assertThat(painel.fornecedoresQueResponderam()).isEqualTo(1);
    }

    /** Semana 1 sem trocas: tomate comprado do hortifruti a 50,00 a caixa. */
    private void semanaSimples() {
        ContagemId contagem = c.contagemFechada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));
        CotacaoId cotacao = c.rodada.preparar(contagem, Cenario.PRAZO).cotacao();
        c.rodada.publicar(cotacao);
        c.relay.fornecedorResponde(cotacao, c.atacado, c.relogio.instant(),
                comPreco(c.arroz, dec("5.00")), comPreco(c.feijao, dec("7.35")), indisponivel(c.tomate));
        c.relay.fornecedorResponde(cotacao, c.hortifruti, c.relogio.instant(), comPreco(c.tomate, dec("50.00")));
        c.rodada.sincronizar(cotacao);
        c.fechamento.gerarPedidos(cotacao).forEach(c.fechamento::marcarEnviado);
    }
}
