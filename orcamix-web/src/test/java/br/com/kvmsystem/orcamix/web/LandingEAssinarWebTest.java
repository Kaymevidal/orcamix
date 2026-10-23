package br.com.kvmsystem.orcamix.web;

import org.junit.jupiter.api.Test;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

class LandingEAssinarWebTest extends IntegracaoWeb {

    @Test
    void landingPublica() throws Exception {
        web.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("landing"));
    }

    @Test
    void assinarPublica() throws Exception {
        web.perform(get("/assinar"))
                .andExpect(status().isOk())
                .andExpect(view().name("assinar"));
    }

    @Test
    void cadastroRedirecionaAoCheckout() throws Exception {
        web.perform(post("/assinar")
                        .with(csrf())
                        .param("restaurante", "Bistrô Teste")
                        .param("nome", "Ana")
                        .param("email", "ana.landing." + System.nanoTime() + "@teste.com.br")
                        .param("senha", "senha-de-teste-123")
                        .param("plano", "MENSAL")
                        .param("aceite", "sim"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/assinar/obrigado*"));
    }

    @Test
    void cadastroSemAceitarOsTermosVoltaParaOFormularioSemCriarConta() throws Exception {
        String email = "ana.sem.aceite." + System.nanoTime() + "@teste.com.br";

        web.perform(post("/assinar")
                        .with(csrf())
                        .param("restaurante", "Bistrô Sem Aceite")
                        .param("nome", "Ana")
                        .param("email", email)
                        .param("senha", "senha-de-teste-123")
                        .param("plano", "MENSAL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/assinar?plano=")));

        // a conta não foi criada: o mesmo e-mail ainda pode se cadastrar
        web.perform(post("/assinar")
                        .with(csrf())
                        .param("restaurante", "Bistrô Com Aceite")
                        .param("nome", "Ana")
                        .param("email", email)
                        .param("senha", "senha-de-teste-123")
                        .param("plano", "MENSAL")
                        .param("aceite", "sim"))
                .andExpect(redirectedUrlPattern("**/assinar/obrigado*"));
    }

    @Test
    void politicasSaoPublicasETemOContatoEOsPrecos() throws Exception {
        String privacidade = web.perform(get("/privacidade")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String termos = web.perform(get("/termos")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(privacidade).contains("Política de privacidade", "LGPD",
                "kvmsystemm@gmail.com");
        org.assertj.core.api.Assertions.assertThat(termos).contains("Termos de uso", "149,00", "1.490,00");
    }

    @Test
    void webhookRespondeOk() throws Exception {
        web.perform(post("/webhooks/mercadopago").param("data.id", "inexistente"))
                .andExpect(status().isOk());
    }

    @Test
    void logadoNaRaizVaiParaSemana() throws Exception {
        var usuario = novaConta("Landing Logado", "Carla");
        web.perform(get("/").with(como(usuario)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/semana")));
    }
}
