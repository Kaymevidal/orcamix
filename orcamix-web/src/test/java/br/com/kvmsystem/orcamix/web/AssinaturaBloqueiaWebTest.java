package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.pagamento.Assinatura;
import br.com.kvmsystem.orcamix.application.pagamento.Plano;
import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A assinatura decide se o restaurante usa as telas; as páginas por link e as políticas seguem abertas. */
class AssinaturaBloqueiaWebTest extends IntegracaoWeb {

    private void assinar(UsuarioDaSessao usuario, StatusDaAssinatura status, Instant criadoEm) {
        persistencia.assinaturas().save(new Assinatura(usuario.restaurante(), Plano.MENSAL, status,
                new BigDecimal("149.00"), "ext-" + UUID.randomUUID(), criadoEm, criadoEm));
    }

    @Test
    void contaSemAssinaturaUsaNormalmente() throws Exception {
        UsuarioDaSessao usuario = novaConta("Conta de Administração", "Admin");

        web.perform(get("/semana").with(como(usuario))).andExpect(status().isOk());
    }

    @Test
    void assinaturaAutorizadaUsaNormalmente() throws Exception {
        UsuarioDaSessao usuario = novaConta("Assinante em Dia", "Ana");
        assinar(usuario, StatusDaAssinatura.AUTORIZADA, Instant.now().minus(Duration.ofDays(90)));

        web.perform(get("/semana").with(como(usuario))).andExpect(status().isOk());
    }

    @Test
    void assinaturaCanceladaVaiParaATelaDeContaInativaComOCodigo() throws Exception {
        UsuarioDaSessao usuario = novaConta("Assinante Cancelado", "Beto");
        assinar(usuario, StatusDaAssinatura.CANCELADA, Instant.now());

        for (String tela : new String[]{"/semana", "/itens", "/fornecedores", "/contagem", "/cotacao", "/pedidos"}) {
            web.perform(get(tela).with(como(usuario))).andExpect(redirectedUrl("/conta-inativa"));
        }
        String pagina = web.perform(get("/conta-inativa").with(como(usuario))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(pagina).contains("PAG-06", "Sua assinatura foi cancelada", "Sair");
    }

    @Test
    void pagamentoPendenteHaMaisDeDoisDiasBloqueiaEDentroDaCarenciaLibera() throws Exception {
        UsuarioDaSessao recente = novaConta("Checkout Recente", "Carla");
        assinar(recente, StatusDaAssinatura.PENDENTE, Instant.now().minus(Duration.ofHours(3)));
        UsuarioDaSessao antigo = novaConta("Checkout Abandonado", "Davi");
        assinar(antigo, StatusDaAssinatura.PENDENTE, Instant.now().minus(Duration.ofDays(3)));

        web.perform(get("/semana").with(como(recente))).andExpect(status().isOk());
        web.perform(get("/semana").with(como(antigo))).andExpect(redirectedUrl("/conta-inativa"));
        assertThat(web.perform(get("/conta-inativa").with(como(antigo))).andReturn().getResponse()
                .getContentAsString()).contains("PAG-04");
    }

    @Test
    void quemEstaLiberadoEAbreAContaInativaVaiParaSemana() throws Exception {
        UsuarioDaSessao usuario = novaConta("Liberado Curioso", "Eva");

        web.perform(get("/conta-inativa").with(como(usuario))).andExpect(redirectedUrl("/semana"));
    }

    @Test
    void bloqueadoAindaLeAsPoliticasEOsLinksNaoSaoAfetados() throws Exception {
        UsuarioDaSessao usuario = novaConta("Pausado", "Fábio");
        assinar(usuario, StatusDaAssinatura.PAUSADA, Instant.now());

        web.perform(get("/termos").with(como(usuario))).andExpect(status().isOk());
        web.perform(get("/privacidade").with(como(usuario))).andExpect(status().isOk());
        // um link inventado continua sendo "não existe", e não uma volta para a conta inativa
        web.perform(get("/l/{t}", "link-inventado").with(como(usuario))).andExpect(status().isNotFound());
    }

    @Test
    void assinaturaDeUmRestauranteNaoBloqueiaOutro() throws Exception {
        UsuarioDaSessao bloqueado = novaConta("Bloqueado", "Gui");
        assinar(bloqueado, StatusDaAssinatura.CANCELADA, Instant.now());
        UsuarioDaSessao vizinho = novaConta("Vizinho", "Hana");

        web.perform(get("/semana").with(como(vizinho))).andExpect(status().isOk());
    }
}
