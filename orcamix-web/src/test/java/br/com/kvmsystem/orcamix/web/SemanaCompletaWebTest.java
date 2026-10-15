package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A semana inteira pela web, como o João e as pessoas dele fazem: cadastros,
 * contagem com lista para o funcionário (que abre o link sem login), cotação
 * com o link do fornecedor (idem), comparação com totais e pedidos.
 */
class SemanaCompletaWebTest extends IntegracaoWeb {

    @Autowired
    private CadastroDeItens itens;
    @Autowired
    private CadastroDeFornecedores fornecedores;
    @Autowired
    private CadastroDeFuncionarios funcionarios;

    private String pagina(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString();
    }

    @Test
    void asemanaInteiraPelaWeb() throws Exception {
        UsuarioDaSessao joao = novaConta("Restaurante do João", "João");
        EstabelecimentoId restaurante = joao.restaurante();

        // 1. cadastros pelas telas
        web.perform(post("/itens").with(como(joao)).with(csrf())
                        .param("descricao", "Arroz agulhinha").param("unidade", "KG")
                        .param("localEstoque", "Despensa").param("consumoSemanal", "20"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/itens"));
        web.perform(post("/itens").with(como(joao)).with(csrf())
                        .param("descricao", "Tomate").param("unidade", "CX")
                        .param("localEstoque", "Câmara fria").param("consumoSemanal", "10"))
                .andExpect(status().is3xxRedirection());
        Item arroz = itens.listarAtivos(restaurante).stream()
                .filter(item -> item.descricao().equals("Arroz agulhinha")).findFirst().orElseThrow();
        Item tomate = itens.listarAtivos(restaurante).stream()
                .filter(item -> item.descricao().equals("Tomate")).findFirst().orElseThrow();

        web.perform(post("/fornecedores").with(como(joao)).with(csrf())
                        .param("nome", "Atacado Bom Preço").param("telefone", "(15) 3222-1100"))
                .andExpect(status().is3xxRedirection());
        Fornecedor atacado = fornecedores.listarAtivos(restaurante).getFirst();
        web.perform(post("/fornecedores/{f}/itens/{i}", atacado.id().valor(), arroz.id().valor())
                        .with(como(joao)).with(csrf()).param("embalagem", "5"))
                .andExpect(status().is3xxRedirection());
        web.perform(post("/fornecedores/{f}/itens/{i}", atacado.id().valor(), tomate.id().valor())
                        .with(como(joao)).with(csrf()).param("embalagem", "4"))
                .andExpect(status().is3xxRedirection());
        assertThat(pagina(web.perform(get("/fornecedores/{f}", atacado.id().valor()).with(como(joao)))
                .andExpect(status().isOk()).andReturn())).contains("Atacado Bom Preço", "Arroz agulhinha");

        web.perform(post("/funcionarios").with(como(joao)).with(csrf())
                        .param("nome", "Maria").param("telefone", "(15) 98888-7777"))
                .andExpect(status().is3xxRedirection());
        Funcionario maria = funcionarios.listarAtivos(restaurante).getFirst();

        // 2. contagem: o arroz fica com a Maria; o tomate o João conta direto
        web.perform(post("/contagem/abrir").with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/contagem"));
        Contagem contagem = persistencia.contagens().findAberta(restaurante).orElseThrow();
        web.perform(post("/contagem/{c}/listas", contagem.id().valor()).with(como(joao)).with(csrf())
                        .param("funcionario", maria.id().valor().toString())
                        .param("itens", arroz.id().valor().toString()))
                .andExpect(status().is3xxRedirection());
        String telaDaContagem = pagina(web.perform(get("/contagem").with(como(joao)))
                .andExpect(status().isOk()).andReturn());
        assertThat(telaDaContagem).contains("Maria", "wa.me/5515988887777", "lista de Maria");

        // 3. a Maria abre o link, sem login, conta e envia — uma vez só
        String tokenDaLista = persistencia.contagens().findAberta(restaurante).orElseThrow()
                .listas().getFirst().token();
        String paginaDaMaria = pagina(web.perform(get("/l/{t}", tokenDaLista)).andExpect(status().isOk()).andReturn());
        assertThat(paginaDaMaria).contains("Arroz agulhinha", "Maria", "Restaurante do João")
                .doesNotContain("Tomate");
        web.perform(post("/l/{t}", tokenDaLista).param("q_" + arroz.id().valor(), "13"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/l/" + tokenDaLista));
        String depoisDoEnvio = pagina(web.perform(get("/l/{t}", tokenDaLista)).andExpect(status().isOk()).andReturn());
        assertThat(depoisDoEnvio).contains("Contagem enviada").doesNotContain("Arroz agulhinha");
        // um segundo envio é recusado, e o link continua sem mostrar nada
        String segundoEnvio = pagina(web.perform(post("/l/{t}", tokenDaLista).param("q_" + arroz.id().valor(), "99"))
                .andExpect(status().isGone()).andReturn());
        assertThat(segundoEnvio).contains("LNK-02").doesNotContain("Arroz agulhinha");

        // 4. o João revisa: aceita a lista, conta o tomate, fecha e vê o que falta comprar
        assertThat(pagina(web.perform(get("/contagem").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Recebida", "Aceitar", "13");
        web.perform(post("/contagem/{c}/listas/{l}/aceitar", contagem.id().valor(),
                        persistencia.contagens().findAberta(restaurante).orElseThrow().listas().getFirst().id().valor())
                        .with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        web.perform(post("/contagem/{c}/itens/{i}", contagem.id().valor(), tomate.id().valor())
                        .with(como(joao)).with(csrf()).param("quantidade", "7,7"))
                .andExpect(status().is3xxRedirection());
        web.perform(post("/contagem/{c}/fechar", contagem.id().valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/contagem/" + contagem.id().valor() + "/necessidade"));
        String necessidade = pagina(web.perform(get("/contagem/{c}/necessidade", contagem.id().valor())
                .with(como(joao))).andExpect(status().isOk()).andReturn());
        assertThat(necessidade).contains("O que falta comprar", "Arroz agulhinha", "7 kg", "Gerar a cotação");

        // 5. a cotação: prazo, links e a resposta do fornecedor, sem login
        String prazo = LocalDateTime.now().plusDays(2).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
        web.perform(post("/cotacao/preparar").with(como(joao)).with(csrf())
                        .param("contagem", contagem.id().valor().toString()).param("prazo", prazo))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/cotacao"));
        Cotacao cotacao = persistencia.cotacoes().findEmAndamento(restaurante).orElseThrow();
        assertThat(pagina(web.perform(get("/cotacao").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Atacado Bom Preço", "Gerar os links");
        web.perform(post("/cotacao/{c}/enviar", cotacao.id().valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(pagina(web.perform(get("/cotacao").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Aguardando", "wa.me/551532221100");

        String tokenDoFornecedor = persistencia.cotacoes().findEmAndamento(restaurante).orElseThrow()
                .fornecedores().getFirst().token().orElseThrow();
        String paginaDoFornecedor = pagina(web.perform(get("/c/{t}", tokenDoFornecedor))
                .andExpect(status().isOk()).andReturn());
        assertThat(paginaDoFornecedor).contains("Atacado Bom Preço", "Arroz agulhinha", "Tomate")
                .doesNotContain("R$ 230")      // o fornecedor nunca vê o total do restaurante
                .doesNotContain("Despensa");   // nem o estoque
        web.perform(post("/c/{t}", tokenDoFornecedor)
                        .param("preco_" + arroz.id().valor(), "5,00")
                        .param("preco_" + tomate.id().valor(), "45,00"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/c/" + tokenDoFornecedor + "?enviado"));
        assertThat(pagina(web.perform(get("/c/{t}", tokenDoFornecedor).param("enviado", ""))
                .andExpect(status().isOk()).andReturn())).contains("Preços enviados");

        // 6. o painel mostra preço por unidade E total — 10 kg × R$ 5,00 + 4 cx × R$ 45,00 = R$ 230,00
        String painel = pagina(web.perform(get("/cotacao").with(como(joao))).andExpect(status().isOk()).andReturn());
        assertThat(painel).contains("Respondeu", "R$ 5,00", "R$ 45,00", "R$ 50,00", "R$ 180,00", "R$ 230,00");

        // 7. pedidos: a mensagem sem preço, o total só para o restaurante
        web.perform(post("/cotacao/{c}/pedidos", cotacao.id().valor()).with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/pedidos"));
        String pedidos = pagina(web.perform(get("/pedidos").with(como(joao))).andExpect(status().isOk()).andReturn());
        assertThat(pedidos).contains("Atacado Bom Preço", "R$ 230,00", "wa.me/551532221100", "Já enviei");
        assertThat(pedidos).contains("10 kg Arroz agulhinha", "4 cx Tomate");
        // virou pedido: o link do fornecedor fecha e não mostra mais itens nem o preço dele
        assertThat(pagina(web.perform(get("/c/{t}", tokenDoFornecedor)).andExpect(status().isGone()).andReturn()))
                .contains("LNK-02").doesNotContain("Arroz agulhinha", "5,00");

        var pedidosDaCotacao = persistencia.pedidos().findByCotacao(restaurante, cotacao.id());
        assertThat(pedidosDaCotacao).hasSize(1);
        web.perform(post("/pedidos/{p}/enviado", pedidosDaCotacao.getFirst().id().valor())
                        .with(como(joao)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(pagina(web.perform(get("/pedidos").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Enviado").doesNotContain("Já enviei");

        // 8. a tela inicial acompanha: pedidos prontos, e dá para começar a próxima semana
        assertThat(pagina(web.perform(get("/semana").with(como(joao))).andExpect(status().isOk()).andReturn()))
                .contains("Pedidos prontos", "Começar a próxima contagem");
        List<Fornecedor> ativos = fornecedores.listarAtivos(restaurante);
        assertThat(ativos).hasSize(1);
    }
}
