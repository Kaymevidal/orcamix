package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.contagem.ContagemDeEstoque;
import br.com.kvmsystem.orcamix.application.contagem.ListasDeContagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Um restaurante nunca vê nem mexe em dado de outro — agora pela porta da
 * web: a Ana tenta usar, pela URL, os ids do João, como faria alguém que
 * copiasse um endereço ou adivinhasse um id.
 */
class IsolamentoWebTest extends IntegracaoWeb {

    @Autowired
    private CadastroDeItens itens;
    @Autowired
    private CadastroDeFornecedores fornecedores;
    @Autowired
    private CadastroDeFuncionarios funcionarios;
    @Autowired
    private ContagemDeEstoque contagem;
    @Autowired
    private ListasDeContagem listas;

    private UsuarioDaSessao joao;
    private UsuarioDaSessao ana;
    private ItemId itemDoJoao;
    private FornecedorId fornecedorDoJoao;
    private FuncionarioId funcionarioDoJoao;
    private ContagemId contagemDoJoao;

    @BeforeEach
    void cadastrosDoJoao() {
        joao = novaConta("Restaurante do João", "João");
        ana = novaConta("Bistrô da Ana", "Ana");
        itemDoJoao = emNomeDe(joao, () -> itens.cadastrar(joao.restaurante(), "Farinha secreta do João", Unidade.KG,
                null, null, new BigDecimal("5")));
        fornecedorDoJoao = emNomeDe(joao, () -> fornecedores.cadastrar(joao.restaurante(), "Moinho do João",
                "(15) 3222-1100", null, null));
        funcionarioDoJoao = emNomeDe(joao, () -> funcionarios.cadastrar(joao.restaurante(), "Funcionário do João",
                "(15) 98888-7777"));
        contagemDoJoao = emNomeDe(joao, () -> contagem.abrir(joao.restaurante(), "João"));
    }

    private String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString();
    }

    @Test
    void anaNaoVeOCadastroDoJoaoNasListas() throws Exception {
        for (String tela : new String[]{"/itens", "/fornecedores", "/funcionarios", "/contagem"}) {
            String pagina = corpo(web.perform(get(tela).with(como(ana))).andExpect(status().isOk()).andReturn());
            assertThat(pagina).as(tela)
                    .doesNotContain("Farinha secreta do João")
                    .doesNotContain("Moinho do João")
                    .doesNotContain("Funcionário do João");
        }
    }

    @Test
    void anaNaoAbrePeloIdOQueEDoJoao() throws Exception {
        String item = corpo(web.perform(get("/itens/{id}", itemDoJoao.valor()).with(como(ana)))
                .andExpect(status().isNotFound()).andReturn());
        assertThat(item).contains("CAD-03").doesNotContain("Farinha secreta do João");

        web.perform(get("/fornecedores/{id}", fornecedorDoJoao.valor()).with(como(ana)))
                .andExpect(status().isNotFound());
        web.perform(get("/funcionarios/{id}", funcionarioDoJoao.valor()).with(como(ana)))
                .andExpect(status().isNotFound());
        web.perform(get("/contagem/{id}/necessidade", contagemDoJoao.valor()).with(como(ana)))
                .andExpect(status().isNotFound());
    }

    @Test
    void anaNaoAlteraNemDesativaNemFechaNadaDoJoao() throws Exception {
        web.perform(post("/itens/{id}/desativar", itemDoJoao.valor()).with(como(ana)).with(csrf()))
                .andExpect(status().isNotFound());
        web.perform(post("/itens/{id}", itemDoJoao.valor()).with(como(ana)).with(csrf())
                        .param("descricao", "Farinha da Ana"))
                .andExpect(status().isNotFound());
        web.perform(post("/fornecedores/{id}/desativar", fornecedorDoJoao.valor()).with(como(ana)).with(csrf()))
                .andExpect(status().isNotFound());
        web.perform(post("/funcionarios/{id}/desativar", funcionarioDoJoao.valor()).with(como(ana)).with(csrf()))
                .andExpect(status().isNotFound());
        web.perform(post("/contagem/{id}/fechar", contagemDoJoao.valor()).with(como(ana)).with(csrf()))
                .andExpect(status().isNotFound());
        web.perform(post("/contagem/{c}/itens/{i}", contagemDoJoao.valor(), itemDoJoao.valor())
                        .with(como(ana)).with(csrf()).param("quantidade", "3"))
                .andExpect(status().isNotFound());

        // nada mudou para o João
        assertThat(itens.listarAtivos(joao.restaurante())).extracting(item -> item.descricao())
                .containsExactly("Farinha secreta do João");
        assertThat(fornecedores.listarAtivos(joao.restaurante())).hasSize(1);
        assertThat(funcionarios.listarAtivos(joao.restaurante())).hasSize(1);
        assertThat(contagem.contagemAberta(joao.restaurante())).isPresent();
        assertThat(contagem.contagemAberta(joao.restaurante()).orElseThrow().estoqueContado()).isEmpty();
    }

    @Test
    void paginaPorLinkMostraSoORestauranteDonoDoLink() throws Exception {
        listaParaAFuncionario();
        String token = persistencia.contagens().findAberta(joao.restaurante()).orElseThrow()
                .listas().getFirst().token();

        String pagina = corpo(web.perform(get("/l/{t}", token)).andExpect(status().isOk()).andReturn());

        assertThat(pagina).contains("Restaurante do João", "Farinha secreta do João")
                .doesNotContain("Bistrô da Ana");
    }

    @Test
    void paginaPorLinkNaoLevaOMenuDeQuemEstiverLogadoNoNavegador() throws Exception {
        listaParaAFuncionario();
        String token = persistencia.contagens().findAberta(joao.restaurante()).orElseThrow()
                .listas().getFirst().token();

        String comAnaLogada = corpo(web.perform(get("/l/{t}", token).with(como(ana)))
                .andExpect(status().isOk()).andReturn());
        String comJoaoLogado = corpo(web.perform(get("/l/{t}", token).with(como(joao)))
                .andExpect(status().isOk()).andReturn());

        for (String pagina : List.of(comAnaLogada, comJoaoLogado)) {
            assertThat(pagina).contains("Restaurante do João", "Farinha secreta do João")
                    .doesNotContain("Menu do sistema", "href=\"/historico\"", "href=\"/semana\"", "Bistrô da Ana");
        }
    }

    @Test
    void linkInventadoEInvalidoSemDizerNada() throws Exception {
        String contagemInvalida = corpo(web.perform(get("/l/{t}", "token-que-nao-existe"))
                .andExpect(status().isNotFound()).andReturn());
        String cotacaoInvalida = corpo(web.perform(get("/c/{t}", "token-que-nao-existe"))
                .andExpect(status().isNotFound()).andReturn());

        assertThat(contagemInvalida).contains("LNK-01");
        assertThat(cotacaoInvalida).contains("LNK-01");
        web.perform(post("/l/{t}", "token-que-nao-existe").param("q_" + itemDoJoao.valor(), "1"))
                .andExpect(status().isNotFound());
        web.perform(post("/c/{t}", "token-que-nao-existe").param("preco_" + itemDoJoao.valor(), "1"))
                .andExpect(status().isNotFound());
    }

    /** Cria a lista pelo caso de uso: o foco deste teste é a página aberta por link. */
    private void listaParaAFuncionario() {
        emNomeDe(joao, () -> listas.enviarLista(joao.restaurante(), contagemDoJoao, funcionarioDoJoao,
                List.of(itemDoJoao)));
    }
}
