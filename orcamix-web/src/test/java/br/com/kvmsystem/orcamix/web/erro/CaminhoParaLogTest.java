package br.com.kvmsystem.orcamix.web.erro;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/** O token de um link nunca vai para o log. */
class CaminhoParaLogTest {

    @ParameterizedTest(name = "{0}{1} vira {2}")
    @CsvSource({
            "'',        /c/Zx8kQw3-segredo,      /c/***",
            "'',        /l/Zx8kQw3-segredo,      /l/***",
            "'',        /c/Zx8kQw3-segredo/algo, /c/***/algo",
            "/orcamix,  /orcamix/l/segredo,      /l/***",
            "'',        /itens/123,              /itens/123",
            "'',        /cotacao,                /cotacao",
            "'',        /contagem/abc,           /contagem/abc",
    })
    void escondeOTokenDasPaginasPorLink(String contexto, String uri, String esperado) {
        MockHttpServletRequest requisicao = new MockHttpServletRequest("GET", uri);
        requisicao.setContextPath(contexto);

        assertThat(CaminhoParaLog.de(requisicao)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} é página por link: {1}")
    @CsvSource({
            "/l/abc, true",
            "/c/abc, true",
            "/cotacao, false",
            "/contagem, false",
    })
    void reconhecePaginaPorLinkSemDependerDoServletPath(String uri, boolean esperado) {
        assertThat(CaminhoParaLog.paginaPorLink(new MockHttpServletRequest("GET", uri))).isEqualTo(esperado);
    }

    @org.junit.jupiter.api.Test
    void caminhoEnormeECortado() {
        String enorme = "/itens/" + "a".repeat(5_000);

        assertThat(CaminhoParaLog.semSegredo(enorme)).hasSizeLessThanOrEqualTo(201);
    }

    @org.junit.jupiter.api.Test
    void textoDigitadoNaoForjaLinhaNoLog() {
        String forjado = "abc\r\n2026-10-14 INFO login ok admin\u2028x\tfim";

        assertThat(CaminhoParaLog.umaLinha(forjado))
                .doesNotContain("\r", "\n", "\u2028", "\t")
                .startsWith("abc??2026");
        assertThat(CaminhoParaLog.umaLinha("x".repeat(5_000))).hasSizeLessThanOrEqualTo(201);
        assertThat(CaminhoParaLog.umaLinha(null)).isEmpty();
    }
}
