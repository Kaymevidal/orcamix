package br.com.kvmsystem.compras.domain.comparacao;

import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.item.ItemId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Quanto a compra vai custar: no total, por fornecedor, e quanto custa cada troca.
 *
 * <p>Rodada usada nas tabelas — A e B responderam, C não respondeu:
 * <pre>
 *   item    qtd   A            B             C (sem resposta, último preço)
 *   arroz   10    5,00         5,50          4,80
 *   feijao   3    7,35         indisponível  —
 *   tomate   4    6,00         5,00          —
 *   oleo     2    indisponível indisponível  8,90
 * </pre>
 * Sugestão: arroz A (50,00), feijão A (22,05), tomate B (20,00), óleo C estimado (17,80).
 * Total sugerido: 109,85.
 */
class TotaisDaCompraTest {

    private final Map<String, FornecedorId> fornecedores = new HashMap<>();
    private final Map<String, ItemId> itens = new HashMap<>();

    private ResultadoComparacao rodadaDaSemana() {
        return ComparacaoPrecos.comparar(List.of(
                OfertaItem.cotada(item("arroz"), fornecedor("A"), dec("5.00"), dec("10")),
                OfertaItem.cotada(item("arroz"), fornecedor("B"), dec("5.50"), dec("10")),
                OfertaItem.semResposta(item("arroz"), fornecedor("C"), dec("4.80"), dec("10")),

                OfertaItem.cotada(item("feijao"), fornecedor("A"), dec("7.35"), dec("3")),
                OfertaItem.indisponivel(item("feijao"), fornecedor("B"), dec("3")),
                OfertaItem.semResposta(item("feijao"), fornecedor("C"), null, dec("3")),

                OfertaItem.cotada(item("tomate"), fornecedor("A"), dec("6.00"), dec("4")),
                OfertaItem.cotada(item("tomate"), fornecedor("B"), dec("5.00"), dec("4")),
                OfertaItem.semResposta(item("tomate"), fornecedor("C"), null, dec("4")),

                OfertaItem.indisponivel(item("oleo"), fornecedor("A"), dec("2")),
                OfertaItem.indisponivel(item("oleo"), fornecedor("B"), dec("2")),
                OfertaItem.semResposta(item("oleo"), fornecedor("C"), dec("8.90"), dec("2"))));
    }

    @Test
    void totalGeralDaCompraSugerida() {
        ResumoCompra resumo = rodadaDaSemana().resumo();

        assertThat(resumo.total()).isEqualTo(dec("109.85"));
        assertThat(resumo.totalSugerido()).isEqualTo(dec("109.85"));
        assertThat(resumo.diferencaParaSugestao()).isEqualTo(dec("0.00"));
        assertThat(resumo.itensEscolhidos()).isEqualTo(4);
        assertThat(resumo.itensTrocados()).isZero();
        assertThat(resumo.itensSemOferta()).isZero();
        assertThat(resumo.contemEstimativa()).isTrue();
    }

    @ParameterizedTest(name = "fornecedor {0}")
    @CsvSource(delimiter = '|', textBlock = """
            # forn | totalCotado | cotados | indisp | semResp | acimaDoMelhor | totalEscolhido | escolhidos | estimativa | respondeu
              A    | 96.05       | 3       | 1      | 0       | 4.00          | 72.05          | 2          | false      | true
              B    | 75.00       | 2       | 2      | 0       | 5.00          | 20.00          | 1          | false      | true
              C    | 0.00        | 0       | 0      | 4       | 0.00          | 17.80          | 1          | true       | false
            """)
    void resumoDaRespostaDeCadaFornecedor(String fornecedor, String totalCotado, int cotados, int indisponiveis,
                                          int semResposta, String acimaDoMelhor, String totalEscolhido,
                                          int escolhidos, boolean estimativa, boolean respondeu) {
        ResumoFornecedor resumo = rodadaDaSemana().resumoDoFornecedor(fornecedor(fornecedor)).orElseThrow();

        assertThat(resumo.totalCotado()).isEqualTo(dec(totalCotado));
        assertThat(resumo.itensCotados()).isEqualTo(cotados);
        assertThat(resumo.itensIndisponiveis()).isEqualTo(indisponiveis);
        assertThat(resumo.itensSemResposta()).isEqualTo(semResposta);
        assertThat(resumo.acimaDoMelhorPreco()).isEqualTo(dec(acimaDoMelhor));
        assertThat(resumo.totalEscolhido()).isEqualTo(dec(totalEscolhido));
        assertThat(resumo.itensEscolhidos()).isEqualTo(escolhidos);
        assertThat(resumo.escolhidoContemEstimativa()).isEqualTo(estimativa);
        assertThat(resumo.respondeu()).isEqualTo(respondeu);
    }

    @Test
    void somaDosPedidosPorFornecedorBateComOTotalGeral() {
        ResultadoComparacao resultado = rodadaDaSemana()
                .sobrescrever(item("arroz"), fornecedor("B"));

        BigDecimal somaDosPedidos = resultado.resumoPorFornecedor().stream()
                .map(ResumoFornecedor::totalEscolhido)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(somaDosPedidos).isEqualTo(resultado.resumo().total());
        assertThat(resultado.resumoPorFornecedor()).extracting(ResumoFornecedor::fornecedor)
                .containsExactly(fornecedor("A"), fornecedor("B"), fornecedor("C"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                                         | trocas               | total  | diferenca | trocados
            sem troca                                      |                      | 109.85 | 0.00      | 0
            arroz no B por qualidade custa 5,00 a mais     | arroz=B              | 114.85 | 5.00      | 1
            tomate no A custa 4,00 a mais                  | tomate=A             | 113.85 | 4.00      | 1
            duas trocas somam                              | arroz=B, tomate=A    | 118.85 | 9.00      | 2
            arroz no C pelo preço estimado sai mais barato | arroz=C              | 107.85 | -2.00     | 1
            trocar e voltar para a sugestão desfaz         | arroz=B, arroz=A     | 109.85 | 0.00      | 0
            escolher o próprio sugerido não é troca        | tomate=B             | 109.85 | 0.00      | 0
            """)
    void quantoCustaCadaTroca(String caso, String trocas, String total, String diferenca, int trocados) {
        ResultadoComparacao resultado = rodadaDaSemana();
        if (trocas != null) {
            for (String troca : trocas.split(",")) {
                String[] partes = troca.strip().split("=");
                resultado = resultado.sobrescrever(item(partes[0]), fornecedor(partes[1]));
            }
        }

        ResumoCompra resumo = resultado.resumo();
        assertThat(resumo.total()).isEqualTo(dec(total));
        assertThat(resumo.totalSugerido()).isEqualTo(dec("109.85"));
        assertThat(resumo.diferencaParaSugestao()).isEqualTo(dec(diferenca));
        assertThat(resumo.itensTrocados()).isEqualTo(trocados);
    }

    @Test
    void diferencaDaTrocaPorItem() {
        ResultadoComparacao resultado = rodadaDaSemana()
                .sobrescrever(item("arroz"), fornecedor("B"));

        assertThat(resultado.diferencaParaSugestao(item("arroz"))).isEqualTo(dec("5.00"));
        assertThat(resultado.diferencaParaSugestao(item("tomate"))).isEqualTo(dec("0.00"));
        assertThat(resultado.resumoDoFornecedor(fornecedor("A")).orElseThrow().totalEscolhido()).isEqualTo(dec("22.05"));
        assertThat(resultado.resumoDoFornecedor(fornecedor("B")).orElseThrow().totalEscolhido()).isEqualTo(dec("75.00"));
    }

    @Test
    void trocaParaEmbalagemMenorPodeSairMaisBarataNoTotal() {
        // B tem o menor preço por caixa, mas só vende de 4 em 4; A vende 3
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(List.of(
                OfertaItem.cotada(item("tomate"), fornecedor("A"), dec("50.00"), dec("3")),
                OfertaItem.cotada(item("tomate"), fornecedor("B"), dec("45.00"), dec("4"))));

        assertThat(resultado.resumo().total()).isEqualTo(dec("180.00"));

        ResultadoComparacao trocado = resultado.sobrescrever(item("tomate"), fornecedor("A"));

        assertThat(trocado.diferencaParaSugestao(item("tomate"))).isEqualTo(dec("-30.00"));
        assertThat(trocado.resumo().total()).isEqualTo(dec("150.00"));
    }

    /**
     * Notação: {@code A=50x3} é A cotando 50,00 por unidade para 3 unidades;
     * {@code A=sem resposta 50x3} é o último preço praticado; {@code A=indisponivel}.
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                                            | ofertas                                      | escolhido | alternativa | economia
            menor por unidade também é o menor total          | A=50x3; B=55x3                               | A         |             |
            embalagem maior encarece o total                  | A=50x3; B=45x4                               | B         | A           | 30.00
            mostra a alternativa de menor total               | A=50x3; B=45x4; C=48x3                       | B         | C           | 36.00
            empate no total não avisa                         | A=60x3; B=45x4                               | B         |             |
            indisponível não é alternativa                    | A=indisponivel; B=45x4                       | B         |             |
            estimativa não é alternativa a preço cotado       | A=sem resposta 30x3; B=45x4                  | B         |             |
            entre estimativas também avisa                    | A=sem resposta 50x3; B=sem resposta 45x4     | B         | A           | 30.00
            quantidade fracionada                             | A=12.90x2.5; B=12.50x3                       | B         | A           | 5.25
            """)
    void avisaQuandoOMenorPorUnidadeNaoEOMenorTotal(String caso, String ofertas, String escolhido,
                                                    String alternativa, String economia) {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(ofertasDoItem("tomate", ofertas));

        assertThat(resultado.escolha(item("tomate")).orElseThrow().fornecedor()).isEqualTo(fornecedor(escolhido));
        if (alternativa == null) {
            assertThat(resultado.economiaNoTotal(item("tomate"))).isEmpty();
        } else {
            assertThat(resultado.economiaNoTotal(item("tomate"))).hasValueSatisfying(aviso -> {
                assertThat(aviso.alternativa().fornecedor()).isEqualTo(fornecedor(alternativa));
                assertThat(aviso.economia()).isEqualTo(dec(economia));
            });
        }
    }

    @Test
    void depoisDeTrocarOAvisoSome() {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(ofertasDoItem("tomate", "A=50x3; B=45x4"));

        // trocar para a alternativa resolve; o resultado original continua avisando
        assertThat(resultado.sobrescrever(item("tomate"), fornecedor("A")).economiaNoTotal(item("tomate"))).isEmpty();
        assertThat(resultado.economiasNoTotal()).hasSize(1);
    }

    @Test
    void avisosDaRodadaNaOrdemDosItens() {
        List<OfertaItem> ofertas = new ArrayList<>();
        ofertas.addAll(ofertasDoItem("tomate", "A=50x3; B=45x4"));
        ofertas.addAll(ofertasDoItem("arroz", "A=5x10; B=6x10"));
        ofertas.addAll(ofertasDoItem("batata", "A=4x20; B=3.50x25"));

        List<EconomiaNoTotal> avisos = ComparacaoPrecos.comparar(ofertas).economiasNoTotal();

        assertThat(avisos).extracting(a -> a.escolha().item()).containsExactly(item("tomate"), item("batata"));
        assertThat(avisos).extracting(EconomiaNoTotal::economia).containsExactly(dec("30.00"), dec("7.50"));
    }

    @Test
    void ofertaMostraPrecoPorUnidadeETotal() {
        OfertaItem cotada = OfertaItem.cotada(item("tomate"), fornecedor("A"), dec("12.90"), dec("2.5"));
        OfertaItem indisponivel = OfertaItem.indisponivel(item("tomate"), fornecedor("B"), dec("3"));

        assertThat(cotada.precoUnitario()).isEqualTo(dec("12.90"));
        assertThat(cotada.total()).contains(dec("32.25"));
        assertThat(indisponivel.total()).isEmpty();
    }

    @Test
    void itemSemOfertaFicaForaDoTotalEEContado() {
        ResultadoComparacao resultado = ComparacaoPrecos.comparar(List.of(
                OfertaItem.cotada(item("arroz"), fornecedor("A"), dec("5.00"), dec("10")),
                OfertaItem.indisponivel(item("sal"), fornecedor("A"), dec("2")),
                OfertaItem.semResposta(item("sal"), fornecedor("B"), null, dec("2"))));

        ResumoCompra resumo = resultado.resumo();
        assertThat(resumo.total()).isEqualTo(dec("50.00"));
        assertThat(resumo.itensEscolhidos()).isEqualTo(1);
        assertThat(resumo.itensSemOferta()).isEqualTo(1);
        assertThat(resultado.diferencaParaSugestao(item("sal"))).isEqualTo(dec("0.00"));
        assertThat(resultado.resumoDoFornecedor(fornecedor("B")).orElseThrow().totalEscolhido()).isEqualTo(dec("0.00"));
    }

    private List<OfertaItem> ofertasDoItem(String nomeItem, String texto) {
        ItemId item = item(nomeItem);
        return Arrays.stream(texto.split(";"))
                .map(String::strip)
                .map(oferta -> {
                    String[] partes = oferta.split("=", 2);
                    FornecedorId fornecedor = fornecedor(partes[0]);
                    String spec = partes[1];
                    if (spec.equals("indisponivel")) {
                        return OfertaItem.indisponivel(item, fornecedor, BigDecimal.ONE);
                    }
                    boolean semResposta = spec.startsWith("sem resposta");
                    String[] precoXQuantidade = spec.replace("sem resposta", "").strip().split("x");
                    BigDecimal preco = dec(precoXQuantidade[0]);
                    BigDecimal quantidade = dec(precoXQuantidade[1]);
                    return semResposta
                            ? OfertaItem.semResposta(item, fornecedor, preco, quantidade)
                            : OfertaItem.cotada(item, fornecedor, preco, quantidade);
                })
                .toList();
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
