package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.item.Unidade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Qual preço vale hoje: a regra que o restaurante vê na vitrine e que entra na
 * comparação. Errar aqui faz o restaurante comprar pelo preço errado.
 */
class CatalogoTest {

    private static final Instant ONTEM = Instant.parse("2026-10-30T12:00:00Z");
    private static final LocalDate HOJE = LocalDate.of(2026, 10, 31);

    private Catalogo catalogoCom(Promocao... promocoes) {
        Catalogo catalogo = Catalogo.vazio(ContaDeFornecedorId.novo());
        catalogo.publicar(ItemDeCatalogo.publicado("Muçarela", Unidade.KG,
                new BigDecimal("38.50"), ONTEM));
        for (Promocao promocao : promocoes) {
            catalogo.adicionar(promocao);
        }
        return catalogo;
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                                  | inicio     | fim        | minima | quantidade | esperado | promocional
            promoção no período, sem mínima         | 2026-10-25 | 2026-11-05 |        | 10         | 32.90    | true
            promoção começa amanhã                  | 2026-11-01 | 2026-11-05 |        | 10         | 38.50    | false
            promoção terminou ontem                 | 2026-10-20 | 2026-10-30 |        | 10         | 38.50    | false
            último dia da promoção ainda vale       | 2026-10-20 | 2026-10-31 |        | 10         | 32.90    | true
            primeiro dia da promoção já vale        | 2026-10-31 | 2026-11-05 |        | 10         | 32.90    | true
            quantidade alcança a mínima             | 2026-10-25 | 2026-11-05 | 10     | 10         | 32.90    | true
            quantidade abaixo da mínima paga tabela | 2026-10-25 | 2026-11-05 | 10     | 9          | 38.50    | false
            """)
    void precoVigente(String caso, String inicio, String fim, String minima,
                      String quantidade, String esperado, boolean promocional) {
        Promocao promocao = new Promocao("Muçarela", new BigDecimal("32.90"),
                LocalDate.parse(inicio), LocalDate.parse(fim),
                minima == null || minima.isBlank() ? null : new BigDecimal(minima),
                null, false);

        Optional<PrecoVigente> vigente = catalogoCom(promocao)
                .precoVigente("Muçarela", new BigDecimal(quantidade), HOJE);

        assertThat(vigente).isPresent();
        assertThat(vigente.get().preco()).isEqualByComparingTo(new BigDecimal(esperado));
        assertThat(vigente.get().promocional()).isEqualTo(promocional);
        assertThat(vigente.get().precoDeTabela()).isEqualByComparingTo(new BigDecimal("38.50"));
    }

    @Test
    void entreDuasPromocoesVigentesValeAMaisBarata() {
        Catalogo catalogo = catalogoCom(
                Promocao.nova("Muçarela", new BigDecimal("35.00"), HOJE.minusDays(1), HOJE.plusDays(3)),
                Promocao.nova("Muçarela", new BigDecimal("31.00"), HOJE.minusDays(1), HOJE.plusDays(1)));

        assertThat(catalogo.precoVigente("Muçarela", BigDecimal.ONE, HOJE))
                .get()
                .extracting(PrecoVigente::preco)
                .isEqualTo(new BigDecimal("31.00"));
    }

    @Test
    void promocaoEncerradaNaoValeMesmoDentroDoPeriodo() {
        Promocao promocao = Promocao.nova("Muçarela", new BigDecimal("32.90"),
                HOJE.minusDays(2), HOJE.plusDays(2));
        promocao.encerrar();

        assertThat(catalogoCom(promocao).precoVigente("Muçarela", BigDecimal.TEN, HOJE))
                .get()
                .extracting(PrecoVigente::promocional)
                .isEqualTo(false);
    }

    @Test
    void itemIndisponivelSaiDaComparacao() {
        Catalogo catalogo = catalogoCom();
        catalogo.item("Muçarela").orElseThrow().marcarIndisponivel();

        assertThat(catalogo.precoVigente("Muçarela", BigDecimal.TEN, HOJE)).isEmpty();
        assertThat(catalogo.disponiveis()).isEmpty();
        assertThat(catalogo.itens()).hasSize(1);
    }

    @Test
    void produtoQueOFornecedorNaoTemNaoRetornaPreco() {
        assertThat(catalogoCom().precoVigente("Picanha", BigDecimal.ONE, HOJE)).isEmpty();
    }

    @Test
    void republicarTrocaOPrecoSemDuplicarOProduto() {
        Catalogo catalogo = catalogoCom();
        catalogo.publicar(ItemDeCatalogo.publicado("muçarela ", Unidade.KG,
                new BigDecimal("41.00"), Instant.parse("2026-10-31T09:00:00Z")));

        assertThat(catalogo.itens()).hasSize(1);
        assertThat(catalogo.precoVigente("Muçarela", BigDecimal.ONE, HOJE))
                .get()
                .extracting(PrecoVigente::preco)
                .isEqualTo(new BigDecimal("41.00"));
    }

    @Test
    void descontoDaPromocaoSaiEmPorcentagem() {
        Promocao promocao = Promocao.nova("Muçarela", new BigDecimal("30.80"),
                HOJE.minusDays(1), HOJE.plusDays(1));

        assertThat(catalogoCom(promocao).precoVigente("Muçarela", BigDecimal.ONE, HOJE)
                .orElseThrow().descontoPercentual())
                .isEqualByComparingTo(new BigDecimal("20.0"));
    }
}
