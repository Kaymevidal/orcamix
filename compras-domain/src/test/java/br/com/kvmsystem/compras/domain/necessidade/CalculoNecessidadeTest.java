package br.com.kvmsystem.compras.domain.necessidade;

import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.item.Unidade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class CalculoNecessidadeTest {

    @ParameterizedTest(name = "{0}: consumo {1}, estoque {2} → {3}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                               | consumo | estoque | esperado
            precisa comprar a diferença          | 10      | 3       | 7
            contado zero compra o consumo todo   | 10      | 0       | 10
            estoque igual ao consumo             | 10      | 10      | 0
            estoque maior que o consumo          | 10      | 15      | 0
            estoque muito maior que o consumo    | 1       | 1000    | 0
            consumo zero                         | 0       | 0       | 0
            consumo zero com estoque             | 0       | 5       | 0
            quantidades fracionadas              | 2.5     | 0.75    | 1.75
            escalas diferentes                   | 10.00   | 3.5     | 6.50
            fração mínima                        | 0.001   | 0       | 0.001
            """)
    void quantidadeNecessaria(String caso, BigDecimal consumo, BigDecimal estoque, BigDecimal esperado) {
        BigDecimal resultado = CalculoNecessidade.quantidadeNecessaria(consumo, estoque);

        assertThat(resultado).isEqualByComparingTo(esperado);
        assertThat(resultado.signum()).isNotNegative();
    }

    @ParameterizedTest(name = "{0}: {1} em embalagem de {2} → {3}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                                   | necessidade | embalagem | esperado
            zero continua zero                       | 0           | 1         | 0
            2,3 caixas sobem para 3                  | 2.3         | 1         | 3
            múltiplo exato não muda                  | 3           | 1         | 3
            qualquer fração acima sobe               | 3.0001      | 1         | 4
            sobe para o saco de 5 kg                 | 7           | 5         | 10
            múltiplo exato do saco                   | 10          | 5         | 10
            um pouco acima abre outro saco           | 10.01       | 5         | 15
            embalagem fracionada                     | 1.2         | 0.5       | 1.5
            necessidade menor que uma embalagem      | 0.01        | 12        | 12
            dúzia exata                              | 12          | 12        | 12
            """)
    void arredondarParaEmbalagem(String caso, BigDecimal necessidade, BigDecimal embalagem, BigDecimal esperado) {
        assertThat(CalculoNecessidade.arredondarParaEmbalagem(necessidade, embalagem))
                .isEqualByComparingTo(esperado);
    }

    @ParameterizedTest(name = "embalagem {0} é rejeitada")
    @CsvSource({"0", "-1", "-0.5"})
    void embalagemInvalida(BigDecimal embalagem) {
        assertThatThrownBy(() -> CalculoNecessidade.arredondarParaEmbalagem(BigDecimal.ONE, embalagem))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "consumo {0}, estoque {1} é rejeitado")
    @CsvSource({"-1, 0", "0, -1", "-5, -5"})
    void quantidadesNegativasSaoRejeitadas(BigDecimal consumo, BigDecimal estoque) {
        assertThatThrownBy(() -> CalculoNecessidade.quantidadeNecessaria(consumo, estoque))
                .isInstanceOf(IllegalArgumentException.class);
    }

    enum Situacao { A_COMPRAR, NADA_A_COMPRAR, SEM_CONTAGEM, IGNORADO }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                                  | consumo | estoque | ativo | situacao       | quantidade
            precisa comprar                         | 10      | 3       | true  | A_COMPRAR      | 7
            contado zero compra o consumo inteiro   | 10      | 0       | true  | A_COMPRAR      | 10
            estoque cobre o consumo                 | 10      | 10      | true  | NADA_A_COMPRAR |
            estoque maior que o consumo             | 10      | 15      | true  | NADA_A_COMPRAR |
            consumo zero não gera compra            | 0       | 0       | true  | NADA_A_COMPRAR |
            não contado fica fora da cotação        | 10      |         | true  | SEM_CONTAGEM   |
            não contado com consumo zero é avisado  | 0       |         | true  | SEM_CONTAGEM   |
            inativo não contado é ignorado          | 10      |         | false | IGNORADO       |
            inativo contado é ignorado              | 10      | 3       | false | IGNORADO       |
            """)
    void calcularPorItem(String caso, BigDecimal consumo, BigDecimal estoque, boolean ativo,
                         Situacao situacao, BigDecimal quantidade) {
        Item item = item("Arroz", consumo);
        if (!ativo) {
            item.desativar();
        }
        Map<ItemId, BigDecimal> contagem = new HashMap<>();
        if (estoque != null) {
            contagem.put(item.id(), estoque);
        }

        ResultadoNecessidade resultado = CalculoNecessidade.calcular(List.of(item), contagem);

        switch (situacao) {
            case A_COMPRAR -> {
                assertThat(resultado.aComprar()).singleElement().satisfies(n -> {
                    assertThat(n.item()).isEqualTo(item);
                    assertThat(n.quantidade()).isEqualByComparingTo(quantidade);
                    assertThat(n.estoqueContado()).isEqualByComparingTo(estoque);
                });
                assertThat(resultado.semContagem()).isEmpty();
            }
            case NADA_A_COMPRAR, IGNORADO -> {
                assertThat(resultado.aComprar()).isEmpty();
                assertThat(resultado.semContagem()).isEmpty();
            }
            case SEM_CONTAGEM -> {
                assertThat(resultado.aComprar()).isEmpty();
                assertThat(resultado.semContagem()).containsExactly(item);
            }
        }
    }

    @Test
    void rodadaCompletaSeparaOQueCompraEAvisaQuantosFicaramSemContagem() {
        Item arroz = item("Arroz", "20");
        Item feijao = item("Feijão", "10");
        Item oleo = item("Óleo", "6");
        Item sal = item("Sal", "2");
        Item acucar = item("Açúcar", "5");
        Item farinha = item("Farinha", "8");
        Item inativo = item("Item descontinuado", "50");
        inativo.desativar();

        Map<ItemId, BigDecimal> contagem = Map.of(
                arroz.id(), new BigDecimal("5"),
                feijao.id(), new BigDecimal("12"),
                acucar.id(), BigDecimal.ZERO);

        ResultadoNecessidade resultado = CalculoNecessidade.calcular(
                List.of(arroz, feijao, oleo, sal, acucar, farinha, inativo), contagem);

        assertThat(resultado.aComprar())
                .extracting(Necessidade::item, n -> n.quantidade().stripTrailingZeros().toPlainString())
                .containsExactly(tuple(arroz, "15"), tuple(acucar, "5"));
        assertThat(resultado.semContagem()).containsExactly(oleo, sal, farinha);
        assertThat(resultado.quantidadeSemContagem()).isEqualTo(3);
    }

    @Test
    void valorNuloNoMapaContaComoNaoContado() {
        Item arroz = item("Arroz", "10");
        Map<ItemId, BigDecimal> contagem = new HashMap<>();
        contagem.put(arroz.id(), null);

        ResultadoNecessidade resultado = CalculoNecessidade.calcular(List.of(arroz), contagem);

        assertThat(resultado.aComprar()).isEmpty();
        assertThat(resultado.semContagem()).containsExactly(arroz);
    }

    @Test
    void contagemNegativaERejeitada() {
        Item arroz = item("Arroz", "10");

        assertThatThrownBy(() -> CalculoNecessidade.calcular(List.of(arroz), Map.of(arroz.id(), new BigDecimal("-1"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void necessidadeSobeParaAEmbalagemDoFornecedor() {
        Item tomate = Item.novo("Tomate", Unidade.CX, new BigDecimal("10"));
        FornecedorItem ceasa = new FornecedorItem(FornecedorId.novo(), tomate.id(), "TOM-01", BigDecimal.ONE);
        FornecedorItem atacado = new FornecedorItem(FornecedorId.novo(), tomate.id(), null, new BigDecimal("4"));

        Necessidade necessidade = CalculoNecessidade
                .calcular(List.of(tomate), Map.of(tomate.id(), new BigDecimal("7.7")))
                .aComprar().getFirst();

        assertThat(necessidade.quantidade()).isEqualByComparingTo("2.3");
        assertThat(ceasa.quantidadeParaPedir(necessidade.quantidade())).isEqualByComparingTo("3");
        assertThat(atacado.quantidadeParaPedir(necessidade.quantidade())).isEqualByComparingTo("4");
    }

    private static Item item(String descricao, String consumo) {
        return item(descricao, new BigDecimal(consumo));
    }

    private static Item item(String descricao, BigDecimal consumo) {
        return Item.novo(descricao, Unidade.KG, consumo);
    }
}
