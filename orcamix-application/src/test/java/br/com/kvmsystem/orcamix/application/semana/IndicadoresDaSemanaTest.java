package br.com.kvmsystem.orcamix.application.semana;

import br.com.kvmsystem.orcamix.application.semana.IndicadoresDaSemana.Indicadores;
import br.com.kvmsystem.orcamix.application.semana.IndicadoresDaSemana.UltimaCompra;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static org.assertj.core.api.Assertions.assertThat;

class IndicadoresDaSemanaTest {

    private final Cenario c = new Cenario().comCatalogo();

    /**
     * Arroz 13 de 20 kg (falta 7, sobe para 10: saco de 5) e tomate 7,7 de 10 cx
     * (falta 2,3, sobe para 4: de 4 em 4). Só o atacado responde.
     */
    private List<PedidoId> compra(String precoDoArroz, String precoDoTomate) {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.tomate, "7.7"));
        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, precoDoArroz), preco(c.tomate, precoDoTomate));
        return c.fechamento.gerarPedidos(c.restaurante, cotacao);
    }

    @Test
    void antesDaPrimeiraCompraNaoHaNumeroParaMostrar() {
        Indicadores indicadores = c.indicadores.calcular(c.restaurante);

        assertThat(indicadores.ultimaCompra()).isEmpty();
        assertThat(indicadores.economia()).isEmpty();
        assertThat(indicadores.estoque().valor()).isEqualByComparingTo("0.00");
        assertThat(indicadores.dataDoEstoque()).isEmpty();
    }

    @Test
    void primeiraCompraTemTotalMasAindaNaoTemEconomia() {
        compra("5.00", "45.00");

        Indicadores indicadores = c.indicadores.calcular(c.restaurante);

        // 10 kg × R$ 5,00 + 4 cx × R$ 45,00
        UltimaCompra ultima = indicadores.ultimaCompra().orElseThrow();
        assertThat(ultima.total()).isEqualByComparingTo("230.00");
        assertThat(ultima.pedidos()).isEqualTo(1);
        assertThat(ultima.data()).isEqualTo(LocalDate.of(2026, 10, 11));
        assertThat(indicadores.economia()).isEmpty();
    }

    @Test
    void economiaComparaOsMesmosItensComOsPrecosDaCompraAnterior() {
        compra("5.00", "45.00");
        compra("4.50", "46.00");

        Indicadores indicadores = c.indicadores.calcular(c.restaurante);

        // arroz: 10 × (5,00 − 4,50) = 5,00 a menos; tomate: 4 × (45,00 − 46,00) = 4,00 a mais
        assertThat(indicadores.ultimaCompra().orElseThrow().total()).isEqualByComparingTo("229.00");
        assertThat(indicadores.economia()).hasValueSatisfying(economia -> {
            assertThat(economia.valor()).isEqualByComparingTo("1.00");
            assertThat(economia.itensComparados()).isEqualTo(2);
            assertThat(economia.economizou()).isTrue();
        });
    }

    @Test
    void compraMaisCaraApareceComoPagouAMais() {
        compra("4.50", "45.00");
        compra("5.00", "45.00");

        assertThat(c.indicadores.calcular(c.restaurante).economia()).hasValueSatisfying(economia -> {
            assertThat(economia.valor()).isEqualByComparingTo("-5.00");
            assertThat(economia.pagouAMais()).isTrue();
        });
    }

    @Test
    void estoqueValeAQuantidadeDaUltimaContagemPeloUltimoPrecoPraticado() {
        // o preço vira "praticado" quando o pedido é enviado ao fornecedor
        compra("5.00", "45.00").forEach(pedido -> c.fechamento.marcarEnviado(c.restaurante, pedido));
        c.contagemFechada(Map.of(c.arroz, "13", c.tomate, "7.7", c.feijao, "3"));

        Indicadores indicadores = c.indicadores.calcular(c.restaurante);

        // 13 × 5,00 + 7,7 × 45,00 = 65,00 + 346,50; o feijão nunca foi comprado
        assertThat(indicadores.estoque().valor()).isEqualByComparingTo("411.50");
        assertThat(indicadores.estoque().itensComPreco()).isEqualTo(2);
        assertThat(indicadores.estoque().itensSemPreco()).isEqualTo(1);
        assertThat(indicadores.dataDoEstoque()).contains(LocalDate.of(2026, 10, 11));
    }

    @Test
    void umRestauranteNaoVeOsNumerosDoOutro() {
        compra("5.00", "45.00").forEach(pedido -> c.fechamento.marcarEnviado(c.restaurante, pedido));
        EstabelecimentoId outro = c.outroRestaurante();

        Indicadores doOutro = c.indicadores.calcular(outro);

        assertThat(doOutro.ultimaCompra()).isEmpty();
        assertThat(doOutro.economia()).isEmpty();
        assertThat(doOutro.estoque().valor()).isEqualByComparingTo("0.00");
    }
}
