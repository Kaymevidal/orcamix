package br.com.kvmsystem.orcamix.web.seguranca;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** A porta do login: limite de tentativas por IP e por e-mail, e o captcha, antes de qualquer senha. */
class FiltroDeLoginTest {

    private static final int TENTATIVAS_POR_IP = 5;
    private static final int FALHAS_POR_EMAIL = 3;

    /** Só aceita a resposta "resolvido". */
    private static final class CaptchaDeTeste implements VerificadorDeCaptcha {
        @Override
        public boolean ativo() {
            return true;
        }

        @Override
        public String chaveDoSite() {
            return "chave";
        }

        @Override
        public boolean confere(String resposta, String ip) {
            return "resolvido".equals(resposta);
        }
    }

    private final FiltroDeLogin filtro = new FiltroDeLogin(
            new LimitadorDeTentativas(Clock.systemUTC(), Duration.ofMinutes(15), 1000),
            new CaptchaDeTeste(), TENTATIVAS_POR_IP, FALHAS_POR_EMAIL);

    private MockHttpServletResponse tentar(String metodo, String caminho, String ip, String email,
                                           String captcha, MockFilterChain cadeia) throws Exception {
        // sem servlet path, como chega fora de um contêiner real: o filtro tem que decidir pela URI
        MockHttpServletRequest requisicao = new MockHttpServletRequest(metodo, caminho);
        requisicao.setRemoteAddr(ip);
        requisicao.setParameter("email", email);
        if (captcha != null) {
            requisicao.setParameter(FiltroDeLogin.CAMPO_DO_CAPTCHA, captcha);
        }
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        filtro.doFilter(requisicao, resposta, cadeia);
        return resposta;
    }

    private boolean passou(MockFilterChain cadeia) {
        return cadeia.getRequest() != null;
    }

    @Test
    void comCaptchaResolvidoAPorta() throws Exception {
        MockFilterChain cadeia = new MockFilterChain();

        MockHttpServletResponse resposta = tentar("POST", "/entrar", "10.0.0.1", "joao@x.com", "resolvido", cadeia);

        assertThat(passou(cadeia)).isTrue();
        assertThat(resposta.getRedirectedUrl()).isNull();
    }

    @Test
    void semCaptchaOuComCaptchaErradoNaoPassa() throws Exception {
        MockFilterChain semCaptcha = new MockFilterChain();
        MockFilterChain errado = new MockFilterChain();

        MockHttpServletResponse a = tentar("POST", "/entrar", "10.0.0.1", "joao@x.com", null, semCaptcha);
        MockHttpServletResponse b = tentar("POST", "/entrar", "10.0.0.1", "joao@x.com", "chute", errado);

        assertThat(passou(semCaptcha)).isFalse();
        assertThat(passou(errado)).isFalse();
        assertThat(a.getRedirectedUrl()).isEqualTo("/entrar?erro=captcha");
        assertThat(b.getRedirectedUrl()).isEqualTo("/entrar?erro=captcha");
    }

    @Test
    void depoisDeMuitasTentativasDoMesmoIpBarraAteComCaptchaCerto() throws Exception {
        for (int i = 0; i < TENTATIVAS_POR_IP; i++) {
            tentar("POST", "/entrar", "10.0.0.2", "email" + i + "@x.com", "resolvido", new MockFilterChain());
        }
        MockFilterChain cadeia = new MockFilterChain();

        MockHttpServletResponse resposta = tentar("POST", "/entrar", "10.0.0.2", "outro@x.com", "resolvido", cadeia);

        assertThat(passou(cadeia)).isFalse();
        assertThat(resposta.getRedirectedUrl()).isEqualTo("/entrar?erro=limite");
        // outro IP não é afetado
        MockFilterChain deOutroIp = new MockFilterChain();
        tentar("POST", "/entrar", "10.0.0.3", "outro@x.com", "resolvido", deOutroIp);
        assertThat(passou(deOutroIp)).isTrue();
    }

    @Test
    void depoisDeSenhasErradasParaOMesmoEmailBarraDeQualquerIp() throws Exception {
        for (int i = 0; i < FALHAS_POR_EMAIL; i++) {
            filtro.registrarFalha("Joao@X.com");
        }
        MockFilterChain cadeia = new MockFilterChain();

        MockHttpServletResponse resposta = tentar("POST", "/entrar", "10.9.9.9", "  joao@x.com ", "resolvido", cadeia);

        assertThat(passou(cadeia)).isFalse();
        assertThat(resposta.getRedirectedUrl()).isEqualTo("/entrar?erro=limite");
    }

    @Test
    void loginCertoZeraAsFalhasDoEmail() throws Exception {
        for (int i = 0; i < FALHAS_POR_EMAIL - 1; i++) {
            filtro.registrarFalha("joao@x.com");
        }
        filtro.registrarSucesso("joao@x.com");
        filtro.registrarFalha("joao@x.com");
        MockFilterChain cadeia = new MockFilterChain();

        tentar("POST", "/entrar", "10.0.0.4", "joao@x.com", "resolvido", cadeia);

        assertThat(passou(cadeia)).isTrue();
    }

    @Test
    void soAgeNoPostDoLogin() throws Exception {
        MockFilterChain pagina = new MockFilterChain();
        MockFilterChain outraRota = new MockFilterChain();

        tentar("GET", "/entrar", "10.0.0.5", "", null, pagina);
        tentar("POST", "/itens", "10.0.0.5", "", null, outraRota);

        assertThat(passou(pagina)).isTrue();
        assertThat(passou(outraRota)).isTrue();
    }
}
