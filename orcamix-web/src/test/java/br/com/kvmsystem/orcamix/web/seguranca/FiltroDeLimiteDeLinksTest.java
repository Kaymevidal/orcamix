package br.com.kvmsystem.orcamix.web.seguranca;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O limite de requisições das páginas por link. As requisições aqui não têm
 * servlet path, como no MockMvc: foi esse o caso em que o filtro não rodava.
 */
class FiltroDeLimiteDeLinksTest {

    private static final int POR_MINUTO = 3;

    /** Relógio que anda quando o teste manda. */
    private static final class RelogioManual extends Clock {
        private Instant agora = Instant.parse("2026-10-14T12:00:00Z");

        void avancar(Duration tempo) {
            agora = agora.plus(tempo);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    private final RelogioManual relogio = new RelogioManual();
    private static final int POR_TOKEN = 5;

    private final FiltroDeLimiteDeLinks filtro = new FiltroDeLimiteDeLinks(
            new LimitadorDeTentativas(relogio, Duration.ofMinutes(1), 1000), POR_MINUTO, POR_TOKEN);

    private MockHttpServletResponse pedir(String metodo, String caminho, String ip, MockFilterChain cadeia)
            throws Exception {
        MockHttpServletRequest requisicao = new MockHttpServletRequest(metodo, caminho);
        requisicao.setRemoteAddr(ip);
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        filtro.doFilter(requisicao, resposta, cadeia);
        return resposta;
    }

    private static boolean passou(MockFilterChain cadeia) {
        return cadeia.getRequest() != null;
    }

    @Test
    void ateOLimiteAsPaginasPorLinkPassam() throws Exception {
        for (int i = 0; i < POR_MINUTO; i++) {
            MockFilterChain cadeia = new MockFilterChain();
            MockHttpServletResponse resposta = pedir("GET", "/l/token", "10.0.0.1", cadeia);

            assertThat(passou(cadeia)).isTrue();
            assertThat(resposta.getStatus()).isEqualTo(200);
        }
    }

    @Test
    void passandoDoLimiteResponde429ComRetryAfterEMensagemEmPortugues() throws Exception {
        for (int i = 0; i < POR_MINUTO; i++) {
            pedir("GET", "/c/token", "10.0.0.2", new MockFilterChain());
        }
        MockFilterChain cadeia = new MockFilterChain();

        MockHttpServletResponse resposta = pedir("GET", "/c/token", "10.0.0.2", cadeia);

        assertThat(passou(cadeia)).isFalse();
        assertThat(resposta.getStatus()).isEqualTo(429);
        assertThat(resposta.getHeader("Retry-After")).isEqualTo("60");
        assertThat(resposta.getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                .contains("Muitas tentativas em pouco tempo");
    }

    @Test
    void oLimiteContaOsDoisTiposDeLinkJuntosEOutroIpNaoEAfetado() throws Exception {
        pedir("GET", "/l/a", "10.0.0.3", new MockFilterChain());
        pedir("POST", "/l/a", "10.0.0.3", new MockFilterChain());
        pedir("GET", "/c/b", "10.0.0.3", new MockFilterChain());

        MockFilterChain doMesmoIp = new MockFilterChain();
        MockFilterChain deOutroIp = new MockFilterChain();
        pedir("GET", "/l/a", "10.0.0.3", doMesmoIp);
        pedir("GET", "/l/a", "10.0.0.4", deOutroIp);

        assertThat(passou(doMesmoIp)).isFalse();
        assertThat(passou(deOutroIp)).isTrue();
    }

    @Test
    void depoisDeUmMinutoOIpVoltaAPassar() throws Exception {
        for (int i = 0; i <= POR_MINUTO; i++) {
            pedir("GET", "/l/token", "10.0.0.5", new MockFilterChain());
        }
        relogio.avancar(Duration.ofSeconds(61));
        MockFilterChain cadeia = new MockFilterChain();

        pedir("GET", "/l/token", "10.0.0.5", cadeia);

        assertThat(passou(cadeia)).isTrue();
    }

    @Test
    void oMesmoLinkMarteladoDeMuitosIpsTambemPara() throws Exception {
        for (int i = 0; i < POR_TOKEN; i++) {
            MockFilterChain cadeia = new MockFilterChain();
            pedir(i % 2 == 0 ? "GET" : "POST", i % 2 == 0 ? "/c/vazado" : "/c/vazado/", "10.1.0." + i, cadeia);
            assertThat(passou(cadeia)).isTrue();
        }
        MockFilterChain deIpNovo = new MockFilterChain();
        MockFilterChain outroLink = new MockFilterChain();

        pedir("GET", "/c/vazado", "10.1.0.99", deIpNovo);
        pedir("GET", "/c/outro", "10.1.0.98", outroLink);

        assertThat(passou(deIpNovo)).isFalse();
        assertThat(passou(outroLink)).isTrue();
    }

    @Test
    void soAgeNasPaginasPorLink() throws Exception {
        for (int i = 0; i < POR_MINUTO * 3; i++) {
            MockFilterChain cadeia = new MockFilterChain();
            pedir("GET", "/semana", "10.0.0.6", cadeia);
            assertThat(passou(cadeia)).isTrue();
        }
    }
}
