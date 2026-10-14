package br.com.kvmsystem.orcamix.web.apresentacao;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvTest {

    @ParameterizedTest(name = "[{0}] vira [{1}]")
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "Arroz agulhinha | Arroz agulhinha",
            "Feijão: 7,35 → 7,50 | Feijão: 7,35 → 7,50",
            "Atacado; filial 2 | `\"Atacado; filial 2\"`",
            "Hortifruti \"Silva\" | `\"Hortifruti \"\"Silva\"\"\"`",
            "=HYPERLINK(\"http://x\") | `\"'=HYPERLINK(\"\"http://x\"\")\"`",
            "+5515999 | '+5515999",
            "-1+2 | '-1+2",
            "@SUM(A1) | '@SUM(A1)",
            "=1;2 | `\"'=1;2\"`"})
    void celulaSeguraParaOExcel(String valor, String esperado) {
        assertThat(Csv.celula(valor)).isEqualTo(esperado);
    }

    @Test
    void celulaVaziaOuNulaFicaVazia() {
        assertThat(Csv.celula(null)).isEmpty();
        assertThat(Csv.celula("")).isEmpty();
    }

    @Test
    void tabulacaoOuQuebraNoComecoTambemNaoViraFormula() {
        assertThat(Csv.celula("\t=1")).isEqualTo("'\t=1");
        assertThat(Csv.celula("\n=1")).isEqualTo("\"'\n=1\"");
    }

    @Test
    void linhaSeparaPorPontoEVirgulaETerminaComoNoWindows() {
        assertThat(Csv.linha(Arrays.asList("14/10/2026 10:43:00", "João", null, "Item; novo")))
                .isEqualTo("14/10/2026 10:43:00;João;;\"Item; novo\"\r\n");
        assertThat(Csv.linha(List.of("a"))).isEqualTo("a\r\n");
    }
}
