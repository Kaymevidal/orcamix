package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O que o João faz quando a semana sai do roteiro: reabre a contagem para
 * corrigir, lança o preço de quem respondeu pelo WhatsApp, prorroga o prazo e
 * cancela a cotação — e outro restaurante não alcança nada disso.
 */
class CorrecoesDaSemanaWebTest extends IntegracaoWeb {

    private static final DateTimeFormatter CAMPO_DE_DATA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    @Autowired
    private CadastroDeItens itens;
    @Autowired
    private CadastroDeFornecedores fornecedores;

    private String pagina(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString();
    }

    @Test
    void reabreLancaPrecoProrrogaECancelaPelaWeb() throws Exception {
        UsuarioDaSessao joao = novaConta("Restaurante do João", "João");
        EstabelecimentoId restaurante = joao.restaurante();
        web.perform(post("/itens").with(como(joao)).with(csrf())
                        .param("descricao", "Arroz agulhinha").param("unidade", "KG")
                        .param("localEstoque", "Despensa").param("consumoSemanal", "20"))
                .andExpect(status().is3xxRedirection());
        web.perform(post("/fornecedores").with(como(joao)).with(csrf())
                        .param("nome", "Atacado Bom Preço").param("telefone", "(15) 3222-1100"))
                .andExpect(status().is3xxRedirection());
        Item arroz = itens.listarAtivos(restaurante).getFirst();
        Fornecedor atacado = fornecedores.listarAtivos(restaurante).getFirst();
        web.perform(post("/fornecedores/{f}/itens/{i}", atacado.id().valor(), arroz.id().valor())
                        .with(como(joao)).with(csrf()).param("embalagem", "1"))
                .andExpect(status().is3xxRedirection());

        // contou errado: reabre, corrige e fecha de novo
        web.perform(post("/contagem/abrir").with(como(joao)).with(csrf())).andExpect(status().is3xxRedirection());
        ContagemId contagem = persistencia.contagens().findAberta(restaurante).orElseThrow().id();
        contar(joao, contagem, arroz, "13");
        web.perform(post("/contagem/{c}/fechar", contagem.valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(pagina(web.perform(get("/contagem/{c}/necessidade", contagem.valor()).with(como(joao)))
                .andExpect(status().isOk()).andReturn())).contains("Reabrir a contagem", "7 kg");
        web.perform(post("/contagem/{c}/reabrir", contagem.valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/contagem"));
        contar(joao, contagem, arroz, "15");
        web.perform(post("/contagem/{c}/fechar", contagem.valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(pagina(web.perform(get("/contagem/{c}/necessidade", contagem.valor()).with(como(joao)))
                .andExpect(status().isOk()).andReturn())).contains("5 kg");

        String prazo = LocalDateTime.now().plusDays(2).format(CAMPO_DE_DATA);
        web.perform(post("/cotacao/preparar").with(como(joao)).with(csrf())
                        .param("contagem", contagem.valor().toString()).param("prazo", prazo))
                .andExpect(status().is3xxRedirection());
        Cotacao cotacao = persistencia.cotacoes().findEmAndamento(restaurante).orElseThrow();
        web.perform(post("/cotacao/{c}/enviar", cotacao.id().valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(pagina(web.perform(get("/cotacao").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Lançar preços", "Mudar o prazo", "Cancelar a cotação");
        // com cotação, a contagem não reabre
        assertThat(pagina(web.perform(post("/contagem/{c}/reabrir", contagem.valor()).with(como(joao)).with(csrf()))
                .andExpect(status().isBadRequest()).andReturn())).contains("CNT-12");

        // o fornecedor respondeu pelo WhatsApp: o João lança por ele
        String lancar = "/cotacao/" + cotacao.id().valor() + "/fornecedores/" + atacado.id().valor() + "/precos";
        assertThat(pagina(web.perform(get(lancar).with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Preços de Atacado Bom Preço", "Arroz agulhinha");
        assertThat(pagina(web.perform(post(lancar).with(como(joao)).with(csrf())
                        .param("preco_" + arroz.id().valor(), "1.000"))
                .andExpect(status().isBadRequest()).andReturn()))
                .contains("CAD-14", "value=\"1.000\"");
        web.perform(post(lancar).with(como(joao)).with(csrf()).param("preco_" + arroz.id().valor(), "4,50"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/cotacao#painel"));
        assertThat(pagina(web.perform(get("/cotacao").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Respondeu", "R$ 4,50", "R$ 22,50");

        // outro restaurante não abre nem grava o formulário desta cotação
        UsuarioDaSessao ana = novaConta("Bistrô da Ana", "Ana");
        web.perform(get(lancar).with(como(ana))).andExpect(status().isNotFound());
        web.perform(post(lancar).with(como(ana)).with(csrf()).param("preco_" + arroz.id().valor(), "1,00"))
                .andExpect(status().isNotFound());
        web.perform(post("/cotacao/{c}/cancelar", cotacao.id().valor()).with(como(ana)).with(csrf()))
                .andExpect(status().isNotFound());

        // prazo no passado é recusado; no futuro, vale
        String ontem = LocalDateTime.now().minusDays(1).format(CAMPO_DE_DATA);
        assertThat(pagina(web.perform(post("/cotacao/{c}/prazo", cotacao.id().valor()).with(como(joao)).with(csrf())
                        .param("prazo", ontem))
                .andExpect(status().isBadRequest()).andReturn())).contains("COT-08");
        String daquiACinco = LocalDateTime.now().plusDays(5).format(CAMPO_DE_DATA);
        web.perform(post("/cotacao/{c}/prazo", cotacao.id().valor()).with(como(joao)).with(csrf())
                        .param("prazo", daquiACinco))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/cotacao"));
        assertThat(persistencia.cotacoes().findById(restaurante, cotacao.id()).orElseThrow().prazoLimite())
                .isAfter(cotacao.prazoLimite());

        // cancela: nenhum pedido, o link fecha e a contagem volta a estar pronta para cotar
        String token = persistencia.cotacoes().findById(restaurante, cotacao.id()).orElseThrow()
                .fornecedores().getFirst().token().orElseThrow();
        web.perform(post("/cotacao/{c}/cancelar", cotacao.id().valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/semana"));
        assertThat(persistencia.cotacoes().findById(restaurante, cotacao.id()).orElseThrow().status())
                .isEqualTo(StatusCotacao.CANCELADA);
        assertThat(pagina(web.perform(get("/c/{t}", token)).andExpect(status().isGone()).andReturn()))
                .contains("LNK-02").doesNotContain("Arroz agulhinha");
        web.perform(get("/cotacao").with(como(joao))).andExpect(redirectedUrl("/semana"));
        assertThat(pagina(web.perform(get("/semana").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Contagem fechada", "Reabrir para corrigir");
        assertThat(persistencia.pedidos().findByCotacao(restaurante, cotacao.id())).isEmpty();
    }

    @Test
    void colaItensDaPlanilhaENadaEntraSeUmaLinhaTemProblema() throws Exception {
        UsuarioDaSessao joao = novaConta("Restaurante do João", "João");

        String recusada = pagina(web.perform(post("/itens/importar").with(como(joao)).with(csrf())
                        .param("planilha", "Arroz\tkg\t20\nFeijão\tpacote\t10"))
                .andExpect(status().isBadRequest()).andReturn());
        assertThat(recusada).contains("Nenhum item foi cadastrado", "Linha 2 (Feijão)", "pacote", "Arroz\tkg\t20");
        assertThat(itens.listarTodos(joao.restaurante())).isEmpty();

        web.perform(post("/itens/importar").with(como(joao)).with(csrf())
                        .param("planilha", "Nome\tUnidade\tConsumo\nArroz\tkg\t20\nFeijão\tquilo\t10"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/itens"));
        web.perform(post("/itens/importar").with(como(joao)).with(csrf())
                        .param("planilha", "arroz;kg;5\nSal;kg;1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("avisos", List.of("Já estavam no cadastro e ficaram como estavam: arroz.")));
        assertThat(itens.listarTodos(joao.restaurante())).extracting(Item::descricao)
                .containsExactly("Arroz", "Feijão", "Sal");
    }

    private void contar(UsuarioDaSessao usuario, ContagemId contagem, Item item, String quantidade) throws Exception {
        web.perform(post("/contagem/{c}/itens/{i}", contagem.valor(), item.id().valor())
                        .with(como(usuario)).with(csrf()).param("quantidade", quantidade))
                .andExpect(status().is3xxRedirection());
    }
}
