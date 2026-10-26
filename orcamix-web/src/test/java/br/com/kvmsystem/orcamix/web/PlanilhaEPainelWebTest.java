package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.util.HtmlUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A planilha do restaurante pela tela de itens, e os números em reais na tela inicial. */
class PlanilhaEPainelWebTest extends IntegracaoWeb {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final Pattern DADOS = Pattern.compile("<textarea name=\"dados\"[^>]*>(.*?)</textarea>",
            Pattern.DOTALL);

    private static byte[] planilha() throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Workbook livro = new Workbook(saida, "OrcaMix", "1.0");
        Worksheet aba = livro.newWorksheet("Estoque");
        String[] titulos = {"Produto", "Und.", "Estoque atual", "Consumo semanal", "Preço"};
        for (int i = 0; i < titulos.length; i++) {
            aba.value(0, i, titulos[i]);
        }
        aba.value(1, 0, "Leite integral");
        aba.value(1, 1, "litros");
        aba.value(1, 2, 4);
        aba.value(1, 3, 12);
        aba.value(1, 4, new BigDecimal("4.79"));
        aba.value(2, 0, "Fermento");
        aba.value(2, 1, "g");
        aba.value(2, 2, 500);
        livro.finish();
        return saida.toByteArray();
    }

    @Test
    void enviaConfereEConfirmaAPlanilha() throws Exception {
        UsuarioDaSessao dono = novaConta("Bistrô da Planilha", "Rita");

        String previa = web.perform(multipart("/itens/planilha")
                        .file(new MockMultipartFile("arquivo", "estoque.xlsx", XLSX, planilha()))
                        .with(como(dono)).with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(previa).contains("Conferir a planilha", "Leite integral", "Cadastrar", "Fica de fora",
                "quantidade contada", "não usada");
        assertThat(persistencia.itens().findAll(dono.restaurante())).isEmpty();

        Matcher dados = DADOS.matcher(previa);
        assertThat(dados.find()).isTrue();
        web.perform(post("/itens/planilha/confirmar").param("dados", HtmlUtils.htmlUnescape(dados.group(1)))
                        .with(como(dono)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/contagem"));

        Item leite = persistencia.itens().findAll(dono.restaurante()).stream().filter(i -> i.descricao().equals("Leite integral"))
                .findFirst().orElseThrow();
        assertThat(leite.unidade()).isEqualTo(Unidade.L);
        assertThat(leite.consumoSemanal()).isEqualByComparingTo("12");
        assertThat(persistencia.itens().findAll(dono.restaurante())).extracting(Item::descricao)
                .doesNotContain("Fermento");
        Contagem contagem = persistencia.contagens().findAberta(dono.restaurante()).orElseThrow();
        assertThat(contagem.quantidadeContada(leite.id()))
                .hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("4"));
    }

    @Test
    void arquivoQueNaoEPlanilhaTemMensagemComCodigo() throws Exception {
        UsuarioDaSessao dono = novaConta("Bistrô do Arquivo", "Rui");
        byte[] ole2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};

        String pagina = web.perform(multipart("/itens/planilha")
                        .file(new MockMultipartFile("arquivo", "estoque.xls", "application/vnd.ms-excel", ole2))
                        .with(como(dono)).with(csrf()))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("CAD-15", "salve como .xlsx").doesNotContain("Exception");
    }

    @Test
    void arquivoGrandeDemaisERecusadoAntesDeLer() throws Exception {
        UsuarioDaSessao dono = novaConta("Bistrô Grande", "Lia");
        byte[] grande = new byte[5 * 1024 * 1024 + 1];

        String pagina = web.perform(multipart("/itens/planilha")
                        .file(new MockMultipartFile("arquivo", "estoque.csv", "text/csv", grande))
                        .with(como(dono)).with(csrf()))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("CAD-16");
    }

    @Test
    void confirmacaoAlteradaNoNavegadorERecusada() throws Exception {
        UsuarioDaSessao dono = novaConta("Bistrô Alterado", "Gil");

        web.perform(post("/itens/planilha/confirmar").param("dados", "Arroz\tQUILO\t\t\t\t")
                        .with(como(dono)).with(csrf()))
                .andExpect(status().isBadRequest());

        assertThat(persistencia.itens().findAll(dono.restaurante())).isEmpty();
    }

    @Test
    void telaInicialMostraOsNumerosEmReaisNoLugarDaAtividadeRecente() throws Exception {
        UsuarioDaSessao dono = novaConta("Bistrô dos Números", "Ana");

        String pagina = web.perform(get("/semana").with(como(dono)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Valor do estoque", "Economia", "Sobre a compra anterior", "Última compra",
                        "Aparece quando a primeira cotação virar pedido.", "R$ 0,00")
                .doesNotContain("Atividade recente");
    }
}
