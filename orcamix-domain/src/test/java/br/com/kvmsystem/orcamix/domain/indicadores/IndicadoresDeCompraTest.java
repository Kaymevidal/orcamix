package br.com.kvmsystem.orcamix.domain.indicadores;

import br.com.kvmsystem.orcamix.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.indicadores.IndicadoresDeCompra.Economia;
import br.com.kvmsystem.orcamix.domain.indicadores.IndicadoresDeCompra.ValorDoEstoque;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoItem;
import br.com.kvmsystem.orcamix.domain.pedido.StatusPedido;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class IndicadoresDeCompraTest {

    private final ItemId arroz = ItemId.novo();
    private final ItemId feijao = ItemId.novo();
    private final ItemId tomate = ItemId.novo();

    private static BigDecimal dec(String valor) {
        return new BigDecimal(valor);
    }

    private static PedidoItem item(ItemId item, String quantidade, String preco) {
        return new PedidoItem(item, dec(quantidade), dec(preco), OrigemPreco.COTADO);
    }

    private static Pedido pedido(PedidoItem... itens) {
        return new Pedido(PedidoId.novo(), CotacaoId.novo(), FornecedorId.novo(), LocalDate.of(2026, 10, 14),
                StatusPedido.RASCUNHO, List.of(itens));
    }

    @Test
    void totalSomaTodosOsPedidosDaCompraComLinhasArredondadas() {
        // 3 × 1,333 = 3,999 → 4,00 na linha; 10 × 5,00 = 50,00
        List<Pedido> compra = List.of(pedido(item(arroz, "3", "1.333")), pedido(item(tomate, "10", "5.00")));

        assertThat(IndicadoresDeCompra.total(compra)).isEqualByComparingTo("54.00");
    }

    @Test
    void compraVaziaTotalizaZeroComCentavos() {
        assertThat(IndicadoresDeCompra.total(List.of())).isEqualTo(dec("0.00"));
    }

    /**
     * A economia usa a quantidade comprada agora: comprar mais na semana
     * não pode parecer que pagou mais caro.
     */
    @ParameterizedTest(name = "antes R$ {0}, agora R$ {1} × {2} → {3}")
    @CsvSource({
            // preço caiu: economizou
            "5.00, 4.50, 10, 5.00",
            // preço subiu: pagou a mais (negativo)
            "4.00, 4.50, 10, -5.00",
            // mesmo preço, quantidade muito maior: economia zero, não negativa
            "4.50, 4.50, 30, 0.00",
            // arredonda por linha, como a nota: 7 × 1,333 = 9,331 → 9,33; 7 × 1,111 = 7,777 → 7,78
            "1.333, 1.111, 7, 1.55",
    })
    void economiaDoMesmoItem(String antes, String agora, String quantidade, String esperado) {
        List<Pedido> anterior = List.of(pedido(item(arroz, "2", antes)));
        List<Pedido> atual = List.of(pedido(item(arroz, quantidade, agora)));

        Economia economia = IndicadoresDeCompra.economia(atual, anterior).orElseThrow();

        assertThat(economia.valor()).isEqualByComparingTo(esperado);
        assertThat(economia.itensComparados()).isEqualTo(1);
    }

    @Test
    void itemQueSoApareceEmUmaDasComprasFicaForaDaComparacao() {
        List<Pedido> anterior = List.of(pedido(item(arroz, "10", "5.00"), item(feijao, "5", "8.00")));
        List<Pedido> atual = List.of(pedido(item(arroz, "10", "4.00")), pedido(item(tomate, "4", "45.00")));

        Economia economia = IndicadoresDeCompra.economia(atual, anterior).orElseThrow();

        assertThat(economia.valor()).isEqualByComparingTo("10.00");
        assertThat(economia.itensComparados()).isEqualTo(1);
        assertThat(economia.economizou()).isTrue();
    }

    @Test
    void itemCompradoDeOutroFornecedorNaCompraAnteriorTambemEntra() {
        List<Pedido> anterior = List.of(pedido(item(tomate, "4", "50.00")));
        List<Pedido> atual = List.of(pedido(item(tomate, "4", "45.00")));

        assertThat(IndicadoresDeCompra.economia(atual, anterior)).map(Economia::valor)
                .hasValueSatisfying(valor -> assertThat(valor).isEqualByComparingTo("20.00"));
    }

    @Test
    void semItemEmComumNaoHaEconomiaParaMostrar() {
        List<Pedido> anterior = List.of(pedido(item(feijao, "5", "8.00")));
        List<Pedido> atual = List.of(pedido(item(arroz, "10", "4.00")));

        assertThat(IndicadoresDeCompra.economia(atual, anterior)).isEmpty();
        assertThat(IndicadoresDeCompra.economia(atual, List.of())).isEmpty();
    }

    @Test
    void economiaNegativaEPagouAMais() {
        Optional<Economia> economia = IndicadoresDeCompra.economia(
                List.of(pedido(item(arroz, "10", "6.00"))), List.of(pedido(item(arroz, "10", "5.00"))));

        assertThat(economia).hasValueSatisfying(e -> {
            assertThat(e.pagouAMais()).isTrue();
            assertThat(e.economizou()).isFalse();
        });
    }

    @Test
    void valorDoEstoqueMultiplicaPeloUltimoPrecoEContaQuemNaoTemPreco() {
        Map<ItemId, BigDecimal> contado = new LinkedHashMap<>();
        contado.put(arroz, dec("12"));      // 12 × 4,10 = 49,20
        contado.put(tomate, dec("2.5"));    // 2,5 × 45,00 = 112,50
        contado.put(feijao, dec("3"));      // nunca comprado: fora do valor
        Map<ItemId, BigDecimal> precos = Map.of(arroz, dec("4.10"), tomate, dec("45.00"));

        ValorDoEstoque estoque = IndicadoresDeCompra.valorDoEstoque(contado, precos);

        assertThat(estoque.valor()).isEqualByComparingTo("161.70");
        assertThat(estoque.itensComPreco()).isEqualTo(2);
        assertThat(estoque.itensSemPreco()).isEqualTo(1);
    }

    @Test
    void itemContadoComZeroNaoPesaNemContaComoSemPreco() {
        ValorDoEstoque estoque = IndicadoresDeCompra.valorDoEstoque(
                Map.of(arroz, dec("0"), feijao, dec("0")), Map.of(arroz, dec("4.10")));

        assertThat(estoque.valor()).isEqualTo(dec("0.00"));
        assertThat(estoque.itensComPreco()).isZero();
        assertThat(estoque.itensSemPreco()).isZero();
    }

    @Test
    void semContagemOEstoqueValeZero() {
        assertThat(IndicadoresDeCompra.valorDoEstoque(Map.of(), Map.of(arroz, dec("4.10"))))
                .isEqualTo(new ValorDoEstoque(dec("0.00"), 0, 0));
    }
}
