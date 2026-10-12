package br.com.kvmsystem.orcamix.domain.comparacao;

import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * As tabelas usam uma notação curta para as ofertas de cada item:
 * <pre>
 *   A=10.00                 A cotou 10,00
 *   A=indisponivel          A respondeu que não tem
 *   A=sem resposta 5.00     A não respondeu; último preço praticado 5,00
 *   A=sem resposta          A não respondeu e nunca vendeu o item
 * </pre>
 * Numa rodada com vários itens: {@code arroz: A=5; B=6 / feijao: B=3; A=4}.
 */
class ComparacaoPrecosTest {

    private final Map<String, FornecedorId> fornecedores = new HashMap<>();
    private final Map<String, ItemId> itens = new HashMap<>();

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                                         | ofertas                                                   | vencedor | origem
            menor preço cotado vence                       | A=10.00; B=9.50; C=11                                     | B        | COTADO
            único fornecedor                               | A=3.20                                                    | A        | COTADO
            indisponível não concorre                      | A=10.00; B=indisponivel                                   | A        | COTADO
            quem não respondeu não concorre com cotado     | A=10.00; B=sem resposta                                   | A        | COTADO
            estimativa nunca vence preço cotado            | A=10.00; B=sem resposta 5.00                              | A        | COTADO
            sem cotação, vale o último preço praticado     | A=indisponivel; B=sem resposta 5.00                       | B        | ESTIMADO
            entre estimativas vence a menor                | A=sem resposta; B=sem resposta 7.00; C=sem resposta 6.00  | C        | ESTIMADO
            ninguém respondeu e há histórico               | A=sem resposta 4.10; B=sem resposta 4.20                  | A        | ESTIMADO
            nenhum preço deixa o item sem oferta           | A=indisponivel; B=sem resposta                            |          |
            todos indisponíveis deixa o item sem oferta    | A=indisponivel; B=indisponivel                            |          |
            empate sem histórico fica com o primeiro       | A=10.00; B=10.00                                          | A        | COTADO
            10.0 e 10.00 são o mesmo preço                 | B=10.0; A=10.00                                           | B        | COTADO
            diferença na terceira casa decide              | A=10.000; B=9.999                                         | B        | COTADO
            """)
    void umItem(String caso, String ofertas, String vencedor, OrigemPreco origem) {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(rodada("item: " + ofertas));
        ItemId item = item("item");

        if (vencedor == null) {
            assertThat(resultado.escolha(item)).isEmpty();
            assertThat(resultado.itensSemOferta()).containsExactly(item);
        } else {
            assertThat(resultado.escolha(item)).hasValueSatisfying(e -> {
                assertThat(e.fornecedor()).isEqualTo(fornecedor(vencedor));
                assertThat(e.origem()).isEqualTo(origem);
                assertThat(e.manual()).isFalse();
            });
            assertThat(resultado.itensSemOferta()).isEmpty();
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                                                 | rodada                                                                  | esperado
            empate vai para quem já ganhou mais itens              | arroz: A=5; B=6 / feijao: B=3; A=4 / oleo: B=2; A=3 / sal: A=1; B=1     | arroz=A, feijao=B, oleo=B, sal=B
            empate é decidido depois, não importa a ordem do item  | sal: A=1; B=1 / arroz: A=5; B=6 / feijao: B=3; A=4 / oleo: B=2; A=3     | sal=B, arroz=A, feijao=B, oleo=B
            empates em cadeia consolidam no mesmo fornecedor       | arroz: A=5; B=5 / feijao: B=3; A=3 / oleo: B=1; A=1                     | arroz=A, feijao=A, oleo=A
            só disputa quem empatou no menor preço                 | arroz: C=1; A=2 / feijao: C=1; A=2 / oleo: A=4; B=4; C=5                | arroz=C, feijao=C, oleo=A
            vitória estimada também conta no desempate             | arroz: A=indisponivel; B=sem resposta 5 / sal: A=1; B=1                 | arroz=B, sal=B
            empate entre estimativas usa o mesmo desempate         | arroz: A=2; B=3 / sal: B=sem resposta 1; A=sem resposta 1               | arroz=A, sal=A
            item sem oferta não atrapalha os outros                | arroz: A=indisponivel / feijao: B=3; A=4                                | feijao=B
            """)
    void rodada(String caso, String rodada, String esperado) {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(rodada(rodada));

        Map<ItemId, FornecedorId> vencedores = new LinkedHashMap<>();
        resultado.escolhas().forEach(e -> vencedores.put(e.item(), e.fornecedor()));

        Map<ItemId, FornecedorId> esperados = new LinkedHashMap<>();
        for (String par : esperado.split(",")) {
            String[] partes = par.strip().split("=");
            esperados.put(item(partes[0]), fornecedor(partes[1]));
        }
        assertThat(vencedores).containsExactlyEntriesOf(esperados);
    }

    @Test
    void quantidadeVemDaOfertaDeCadaFornecedor() {
        ItemId tomate = item("tomate");
        FornecedorId a = fornecedor("A");
        FornecedorId b = fornecedor("B");

        // Mesma necessidade, embalagens diferentes: A pede 3 caixas, B pede 4
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(List.of(
                OfertaItem.cotada(tomate, a, dec("50"), dec("3")),
                OfertaItem.cotada(tomate, b, dec("45"), dec("4"))));

        Escolha escolha = resultado.escolha(tomate).orElseThrow();
        assertThat(escolha.fornecedor()).isEqualTo(b);
        assertThat(escolha.quantidade()).isEqualByComparingTo("4");
        assertThat(escolha.total()).isEqualByComparingTo("180.00");
    }

    @ParameterizedTest(name = "{0} × {1} = {2}")
    @CsvSource({
            "3.333, 3, 10.00",
            "1.005, 1, 1.01",
            "12.90, 2.5, 32.25",
            "0.10, 0.3, 0.03",
    })
    void totalArredondaAoCentavo(BigDecimal preco, BigDecimal quantidade, String esperado) {
        Escolha escolha = new Escolha(ItemId.novo(), FornecedorId.novo(), preco, quantidade, OrigemPreco.COTADO, false);

        assertThat(escolha.total()).isEqualTo(new BigDecimal(esperado));
    }

    @Test
    void usuarioSobrescreveAEscolhaComUmClique() {
        ResultadoComparacao original = ComparacaoPrecos.comparar(rodada("arroz: A=5; B=6 / feijao: A=3; B=4"));

        ResultadoComparacao alterado = original.sobrescrever(item("arroz"), fornecedor("B"));

        Escolha arroz = alterado.escolha(item("arroz")).orElseThrow();
        assertThat(arroz.fornecedor()).isEqualTo(fornecedor("B"));
        assertThat(arroz.precoUnitario()).isEqualByComparingTo("6");
        assertThat(arroz.origem()).isEqualTo(OrigemPreco.COTADO);
        assertThat(arroz.manual()).isTrue();
        assertThat(alterado.escolha(item("feijao")).orElseThrow().manual()).isFalse();
        assertThat(alterado.sugestao(item("arroz")).orElseThrow().fornecedor()).isEqualTo(fornecedor("A"));

        // o resultado original não muda
        assertThat(original.escolha(item("arroz")).orElseThrow().fornecedor()).isEqualTo(fornecedor("A"));
    }

    @Test
    void sobrescreverParaQuemNaoRespondeuContinuaEstimado() {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(rodada("arroz: A=5; B=sem resposta 4"))
                .sobrescrever(item("arroz"), fornecedor("B"));

        Escolha arroz = resultado.escolha(item("arroz")).orElseThrow();
        assertThat(arroz.origem()).isEqualTo(OrigemPreco.ESTIMADO);
        assertThat(arroz.manual()).isTrue();
        assertThat(resultado.resumo().contemEstimativa()).isTrue();
        assertThat(resultado.resumoDoFornecedor(fornecedor("B")).orElseThrow().escolhidoContemEstimativa()).isTrue();
    }

    @ParameterizedTest(name = "não sobrescreve para {0}")
    @CsvSource(delimiter = '|', textBlock = """
            fornecedor indisponível          | B
            fornecedor sem resposta e preço  | C
            fornecedor sem oferta no item    | D
            """)
    void naoSobrescreveSemPreco(String caso, String fornecedor) {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(rodada("arroz: A=5; B=indisponivel; C=sem resposta"));
        fornecedor("D");

        assertThatThrownBy(() -> resultado.sobrescrever(item("arroz"), fornecedor(fornecedor)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ofertaDuplicadaERejeitada() {
        ItemId arroz = item("arroz");
        FornecedorId a = fornecedor("A");

        assertThatThrownBy(() -> ComparacaoPrecos.comparar(List.of(
                OfertaItem.cotada(arroz, a, dec("5"), dec("1")),
                OfertaItem.cotada(arroz, a, dec("4"), dec("1")))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicada");
    }

    @Test
    void semOfertasResultadoVazio() {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(List.of());

        assertThat(resultado.escolhas()).isEmpty();
        assertThat(resultado.itensSemOferta()).isEmpty();
        assertThat(resultado.resumoPorFornecedor()).isEmpty();
        assertThat(resultado.resumo().total()).isEqualTo(new BigDecimal("0.00"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                               | situacao     | preco | quantidade
            cotada sem preço                     | COTADA       |       | 1
            cotada com preço zero                | COTADA       | 0     | 1
            cotada com preço negativo            | COTADA       | -1    | 1
            indisponível com preço               | INDISPONIVEL | 5     | 1
            sem resposta com preço zero          | SEM_RESPOSTA | 0     | 1
            quantidade zero                      | COTADA       | 5     | 0
            quantidade negativa                  | COTADA       | 5     | -1
            """)
    void ofertaInvalida(String caso, SituacaoOferta situacao, BigDecimal preco, BigDecimal quantidade) {
        assertThatThrownBy(() -> new OfertaItem(ItemId.novo(), FornecedorId.novo(), situacao, preco, quantidade))
                .isInstanceOfAny(IllegalArgumentException.class, NullPointerException.class);
    }

    // --- notação das tabelas ---

    private List<OfertaItem> rodada(String texto) {
        List<OfertaItem> ofertas = new ArrayList<>();
        for (String blocoItem : texto.split("/")) {
            String[] partes = blocoItem.split(":", 2);
            ItemId item = item(partes[0].strip());
            for (String oferta : partes[1].split(";")) {
                String[] fornecedorESpec = oferta.split("=", 2);
                ofertas.add(oferta(item, fornecedor(fornecedorESpec[0].strip()), fornecedorESpec[1].strip()));
            }
        }
        return ofertas;
    }

    private static OfertaItem oferta(ItemId item, FornecedorId fornecedor, String spec) {
        BigDecimal quantidade = BigDecimal.ONE;
        if (spec.equals("indisponivel")) {
            return OfertaItem.indisponivel(item, fornecedor, quantidade);
        }
        if (spec.startsWith("sem resposta")) {
            String ultimoPreco = spec.substring("sem resposta".length()).strip();
            return OfertaItem.semResposta(item, fornecedor, ultimoPreco.isEmpty() ? null : dec(ultimoPreco), quantidade);
        }
        return OfertaItem.cotada(item, fornecedor, dec(spec), quantidade);
    }

    private FornecedorId fornecedor(String nome) {
        return fornecedores.computeIfAbsent(nome, n -> FornecedorId.novo());
    }

    private ItemId item(String nome) {
        return itens.computeIfAbsent(nome, n -> ItemId.novo());
    }

    private static BigDecimal dec(String valor) {
        return new BigDecimal(valor);
    }
}
