package br.com.kvmsystem.orcamix.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login por e-mail e senha, sessão, CSRF, limite de tentativas e cabeçalhos de segurança. */
class LoginEHeadersWebTest extends IntegracaoWeb {

    private static final String SENHA = "senha-de-teste-123";

    private String emailDeUmaContaNova() {
        String email = "login." + UUID.randomUUID() + "@teste.com.br";
        contas.criarConta("Restaurante do Login", java.time.ZoneId.of("America/Sao_Paulo"), "João", email, SENHA);
        return email;
    }

    @Test
    void telasDoRestauranteExigemLogin() throws Exception {
        for (String tela : new String[]{"/semana", "/itens", "/fornecedores", "/funcionarios", "/contagem",
                "/cotacao", "/pedidos", "/historico", "/historico.csv"}) {
            web.perform(get(tela)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/entrar"));
        }
    }

    @Test
    void loginCertoAbreASessaoEAsTelasDoRestaurante() throws Exception {
        String email = emailDeUmaContaNova();

        MvcResult login = web.perform(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/semana")).andReturn();
        MockHttpSession sessao = (MockHttpSession) login.getRequest().getSession(false);

        assertThat(sessao).isNotNull();
        String semana = web.perform(get("/semana").session(sessao)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(semana).contains("Olá, João", "Restaurante do Login");
        // a entrada já aparece no histórico, em nome de quem entrou
        String historico = web.perform(get("/historico").session(sessao)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(historico).contains("Entrou no sistema", "Entrou com e-mail e senha");
    }

    @Test
    void emailEmMaiusculasEEspacosTambemEntra() throws Exception {
        String email = emailDeUmaContaNova();

        web.perform(post("/entrar").with(csrf()).param("email", "  " + email.toUpperCase() + " ").param("senha", SENHA))
                .andExpect(redirectedUrl("/semana"));
    }

    @Test
    void senhaRedefinidaDerrubaASessaoQueJaEstavaAberta() throws Exception {
        String email = emailDeUmaContaNova();
        MvcResult login = web.perform(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA))
                .andExpect(redirectedUrl("/semana")).andReturn();
        MockHttpSession sessao = (MockHttpSession) login.getRequest().getSession(false);
        web.perform(get("/semana").session(sessao)).andExpect(status().isOk());

        contas.redefinirSenha(email, "outra-senha-boa-456");

        web.perform(get("/semana").session(sessao)).andExpect(redirectedUrl("/entrar?erro=sessao"));
        assertThat(sessao.isInvalid()).isTrue();
        assertThat(web.perform(get("/entrar").param("erro", "sessao")).andReturn().getResponse()
                .getContentAsString()).contains("Sua sessão terminou");
    }

    @Test
    void senhaErradaEEmailInexistenteRespondemIgual() throws Exception {
        String email = emailDeUmaContaNova();

        web.perform(post("/entrar").with(csrf()).param("email", email).param("senha", "senha-errada-123"))
                .andExpect(redirectedUrl("/entrar?erro=credenciais"));
        web.perform(post("/entrar").with(csrf()).param("email", "ninguem@teste.com.br").param("senha", SENHA))
                .andExpect(redirectedUrl("/entrar?erro=credenciais"));
    }

    @Test
    void depoisDeCincoSenhasErradasBarraAteACertaEOutroEmailNaoEAfetado() throws Exception {
        String email = emailDeUmaContaNova();
        String outro = emailDeUmaContaNova();
        for (int i = 0; i < 5; i++) {
            web.perform(post("/entrar").with(csrf()).param("email", email).param("senha", "errada-" + i + "-123"))
                    .andExpect(redirectedUrl("/entrar?erro=credenciais"));
        }

        web.perform(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA))
                .andExpect(redirectedUrl("/entrar?erro=limite"));
        web.perform(post("/entrar").with(csrf()).param("email", outro).param("senha", SENHA))
                .andExpect(redirectedUrl("/semana"));
    }

    @Test
    void postSemTokenCsrfEhRecusado() throws Exception {
        UUID semUsuario = UUID.randomUUID();
        var joao = novaConta("Restaurante do CSRF", "Joao " + semUsuario);

        web.perform(post("/itens").with(como(joao)).param("descricao", "Arroz").param("unidade", "KG"))
                .andExpect(status().isForbidden());
        // htmx não mostra resposta de erro: a página recarrega e pega um token novo
        web.perform(post("/itens").with(como(joao)).header("HX-Request", "true").param("descricao", "Arroz"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("HX-Refresh", "true"));
    }

    @Test
    void loginComFormularioVencidoNaoEntraEExplicaEmPortugues() throws Exception {
        String email = emailDeUmaContaNova();

        MvcResult tentativa = web.perform(post("/entrar").param("email", email).param("senha", SENHA))
                .andExpect(redirectedUrl("/entrar?erro=expirou")).andReturn();
        assertThat(tentativa.getRequest().getSession(false))
                .satisfiesAnyOf(sessao -> assertThat(sessao).isNull(),
                        sessao -> assertThat(sessao.getAttribute("SPRING_SECURITY_CONTEXT")).isNull());
        assertThat(web.perform(get("/entrar").param("erro", "expirou")).andReturn().getResponse()
                .getContentAsString()).contains("A página ficou aberta tempo demais");
        web.perform(post("/sair")).andExpect(redirectedUrl("/entrar?saiu"));
    }

    @Test
    void erroBarradoAntesDoControllerViraTelaEmPortugues() throws Exception {
        String csrfVencido = web.perform(get("/error")
                        .requestAttr("jakarta.servlet.error.status_code", 403)
                        .requestAttr("jakarta.servlet.error.request_uri", "/itens")
                        .requestAttr("SPRING_SECURITY_403_EXCEPTION",
                                new org.springframework.security.web.csrf.MissingCsrfTokenException("x")))
                .andExpect(status().isForbidden()).andReturn().getResponse().getContentAsString();
        String recusado = web.perform(get("/error")
                        .requestAttr("jakarta.servlet.error.status_code", 400)
                        .requestAttr("jakarta.servlet.error.request_uri", "/c/abc;x=1"))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        String quebrado = web.perform(get("/error")
                        .requestAttr("jakarta.servlet.error.status_code", 500)
                        .requestAttr("jakarta.servlet.error.exception", new IllegalStateException("segredo interno")))
                .andExpect(status().isInternalServerError()).andReturn().getResponse().getContentAsString();

        assertThat(csrfVencido).contains("A página ficou aberta tempo demais", "WEB-403")
                .doesNotContain("Whitelabel", "Forbidden");
        // página por link: sem o caminho para as telas do restaurante
        assertThat(recusado).contains("WEB-400").doesNotContain("Voltar para a tela inicial", "Bad Request");
        assertThat(quebrado).contains("SIS-").doesNotContain("segredo interno", "IllegalStateException");
    }

    @Test
    void paginaDeLoginTemCabecalhosDeSeguranca() throws Exception {
        web.perform(get("/entrar"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("default-src 'self'"),
                                org.hamcrest.Matchers.containsString("frame-ancestors 'none'"),
                                org.hamcrest.Matchers.containsString("object-src 'none'"),
                                org.hamcrest.Matchers.containsString("challenges.cloudflare.com"))))
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("Permissions-Policy", org.hamcrest.Matchers.containsString("camera=()")))
                .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void naoMostraStacktraceNemDetalheTecnico() throws Exception {
        var usuario = novaConta("Restaurante dos Erros", "Joao " + UUID.randomUUID());

        String idInvalido = web.perform(get("/itens/{id}", "isto-nao-e-um-id").with(como(usuario)))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        String rotaInexistente = web.perform(get("/nao-existe").with(como(usuario)))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();

        assertThat(idInvalido).contains("WEB-400").doesNotContain("Exception").doesNotContain("at br.com");
        assertThat(rotaInexistente).contains("WEB-404").doesNotContain("Exception");
    }

    @Test
    void paginaDeSaudeResponde() throws Exception {
        web.perform(get("/saude")).andExpect(status().isOk());
    }
}
