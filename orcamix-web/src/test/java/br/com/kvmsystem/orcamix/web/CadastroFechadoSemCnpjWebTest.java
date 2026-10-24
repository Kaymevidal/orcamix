package br.com.kvmsystem.orcamix.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Enquanto a empresa não informa razão social, CNPJ e endereço, o cadastro público com cobrança
 * fica fechado: não se vende sem mostrar quem vende. Nenhum dado de empresa é configurado aqui.
 */
@SpringBootTest(properties = {
        "orcamix.captcha.modo=desligado",
        "orcamix.url-publica=https://orcamix.teste",
        "orcamix.limites.login-por-ip=10000",
        "server.servlet.session.cookie.secure=false",
        "orcamix.empresa.razao-social=",
        "orcamix.empresa.cnpj=",
        "orcamix.empresa.endereco="
})
class CadastroFechadoSemCnpjWebTest extends IntegracaoWeb {

    @Test
    void assinarMostraQueOCadastroAbreEmBreve() throws Exception {
        String pagina = web.perform(get("/assinar")).andExpect(status().isOk())
                .andExpect(view().name("assinar-fechado")).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("O cadastro abre em breve", "kvmsystemm@gmail.com");
        assertThat(pagina).doesNotContain("Ir para o pagamento");
    }

    @Test
    void postNoCadastroNaoCriaContaNemAbreCheckout() throws Exception {
        String email = "fechado." + System.nanoTime() + "@teste.com.br";

        web.perform(post("/assinar").with(csrf())
                        .param("restaurante", "Bistrô Fechado").param("nome", "Ana").param("email", email)
                        .param("senha", "senha-de-teste-123").param("plano", "MENSAL").param("aceite", "sim"))
                .andExpect(redirectedUrl("/assinar"));

        // o e-mail continua livre: nenhuma conta foi criada (se tivesse sido, isto falharia com EMAIL_EM_USO)
        contas.criarConta("Restaurante Livre", java.time.ZoneId.of("America/Sao_Paulo"), "Ana", email,
                "senha-de-teste-123");
    }

    @Test
    void asPoliticasEARodapeContinuamNoArSemCnpjEIdentificamAKvmSystem() throws Exception {
        String termos = web.perform(get("/termos")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        String landing = web.perform(get("/")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();

        assertThat(termos).contains("KVM System").doesNotContain("CNPJ");
        assertThat(landing).contains("KVM System").doesNotContain("CNPJ");
    }
}
