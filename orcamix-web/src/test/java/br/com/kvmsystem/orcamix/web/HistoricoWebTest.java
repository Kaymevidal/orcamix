package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A trilha de auditoria pela web: o que o responsável faz nas telas aparece no
 * Histórico em nome dele, sem telefone, só para o restaurante dele, e a
 * planilha baixada não vira fórmula no Excel.
 */
class HistoricoWebTest extends IntegracaoWeb {

    @Autowired
    private CadastroDeFornecedores fornecedores;

    private String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void acoesNasTelasAparecemNoHistoricoEmNomeDeQuemFezESemTelefone() throws Exception {
        UsuarioDaSessao joao = novaConta("Restaurante do Histórico", "João Auditado");
        web.perform(post("/itens").with(como(joao)).with(csrf())
                        .param("descricao", "Arroz agulhinha").param("unidade", "KG").param("consumoSemanal", "20"))
                .andExpect(status().is3xxRedirection());
        web.perform(post("/fornecedores").with(como(joao)).with(csrf())
                        .param("nome", "Atacado Bom Preço").param("telefone", "(15) 99123-1100"))
                .andExpect(status().is3xxRedirection());
        Fornecedor atacado = fornecedores.listarAtivos(joao.restaurante()).getFirst();
        web.perform(post("/fornecedores/{id}", atacado.id().valor()).with(como(joao)).with(csrf())
                        .param("nome", "Atacado Bom Preço").param("telefone", "(15) 99876-5432"))
                .andExpect(status().is3xxRedirection());

        String historico = corpo(web.perform(get("/historico").with(como(joao))).andExpect(status().isOk()).andReturn());

        assertThat(historico).contains("Histórico de atividades", "João Auditado",
                "Cadastrou item", "Arroz agulhinha (kg), consumo de 20 por semana",
                "Cadastrou fornecedor", "Alterou fornecedor", "Atacado Bom Preço — WhatsApp alterado");
        assertThat(historico).doesNotContain("99876", "99123", "+5515");
    }

    @Test
    void umRestauranteNaoVeOHistoricoDoOutro() throws Exception {
        UsuarioDaSessao joao = novaConta("Restaurante do João", "João");
        UsuarioDaSessao ana = novaConta("Bistrô da Ana", "Ana");
        web.perform(post("/itens").with(como(joao)).with(csrf())
                        .param("descricao", "Farinha secreta do João").param("unidade", "KG"))
                .andExpect(status().is3xxRedirection());

        String daAna = corpo(web.perform(get("/historico").with(como(ana))).andExpect(status().isOk()).andReturn());
        String planilhaDaAna = corpo(web.perform(get("/historico.csv").with(como(ana)))
                .andExpect(status().isOk()).andReturn());

        assertThat(daAna).doesNotContain("Farinha secreta do João").contains("Nenhuma atividade registrada");
        assertThat(planilhaDaAna).doesNotContain("Farinha secreta do João");
    }

    @Test
    void filtroEPaginaInvalidosNaoQuebramATela() throws Exception {
        UsuarioDaSessao joao = novaConta("Restaurante dos Filtros", "João");

        web.perform(get("/historico").with(como(joao)).param("categoria", "NAO_EXISTE").param("pagina", "abc"))
                .andExpect(status().isOk());
        web.perform(get("/historico").with(como(joao)).param("categoria", "CONTAGEM").param("pagina", "-5"))
                .andExpect(status().isOk());
        web.perform(get("/historico").with(como(joao)).param("pagina", "999999999999"))
                .andExpect(status().isOk());
    }

    @Test
    void planilhaBaixaComoAnexoSemVirarFormulaEFicaRegistrada() throws Exception {
        UsuarioDaSessao joao = novaConta("Restaurante da Planilha", "João");
        web.perform(post("/itens").with(como(joao)).with(csrf())
                        .param("descricao", "=HYPERLINK(\"http://golpe.example\")").param("unidade", "UN"))
                .andExpect(status().is3xxRedirection());

        MvcResult resultado = web.perform(get("/historico.csv").with(como(joao)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment; filename=\"historico-orcamix-")))
                .andReturn();
        String planilha = corpo(resultado);

        assertThat(planilha).startsWith("\uFEFFData e hora;Quem;Papel;Área;Ação;Detalhe\r\n");
        assertThat(planilha).contains(";João;Usuário;Cadastros;Cadastrou item;")
                .contains("\"'=HYPERLINK(\"\"http://golpe.example\"\") (un), consumo de 0 por semana\"")
                .doesNotContain(";=HYPERLINK");

        String historico = corpo(web.perform(get("/historico").with(como(joao))).andExpect(status().isOk()).andReturn());
        assertThat(historico).contains("Baixou o histórico", "1 atividade, todas as áreas");
    }
}
