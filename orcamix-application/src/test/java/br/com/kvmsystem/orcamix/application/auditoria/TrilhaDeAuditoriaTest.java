package br.com.kvmsystem.orcamix.application.auditoria;

import br.com.kvmsystem.orcamix.application.auditoria.TrilhaDeAuditoria.PaginaDaTrilha;
import br.com.kvmsystem.orcamix.application.contagem.ListaParaRevisar;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.CategoriaDeAtividade;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAutor;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.naoTem;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * A trilha de auditoria: cada ação que muda dado do restaurante deixa uma
 * linha com quem fez, o quê e quando — o responsável pelo que fez na tela, o
 * funcionário e o fornecedor pelo que enviaram no link. Ação que não muda nada
 * ou que é recusada não deixa linha. Telefone e e-mail não aparecem.
 */
class TrilhaDeAuditoriaTest {

    private final Cenario c = new Cenario();

    @Test
    void cadastroDoCatalogoFicaNaTrilhaEmNomeDoResponsavel() {
        c.comCatalogo();

        List<Atividade> atividades = c.atividadesEmOrdem(c.restaurante);
        assertThat(atividades).hasSize(14)
                .allSatisfy(a -> {
                    assertThat(a.autor().tipo()).isEqualTo(TipoDeAutor.USUARIO);
                    assertThat(a.autor().nome()).isEqualTo("João");
                    assertThat(a.quando()).isEqualTo(Cenario.DOMINGO);
                });
        assertThat(atividades).extracting(Atividade::tipo, Atividade::detalhe).contains(
                tuple(ITEM_CADASTRADO, "Arroz agulhinha (kg), consumo de 20 por semana"),
                tuple(ITEM_CADASTRADO, "Óleo de soja (L), consumo de 6 por semana"),
                tuple(FORNECEDOR_CADASTRADO, "Hortifruti Silva"),
                tuple(ITEM_VINCULADO, "Arroz agulhinha em Atacado Bom Preço — embalagem 5 kg, código ARR5"),
                tuple(ITEM_VINCULADO, "Tomate em Hortifruti Silva — embalagem 1 cx"),
                tuple(FUNCIONARIO_CADASTRADO, "Maria"));
        assertThat(atividades.getFirst().detalhe()).startsWith("Arroz agulhinha");
        assertThat(atividades.getLast().detalhe()).isEqualTo("Pedro");
    }

    @Test
    void aSemanaInteiraFicaNaTrilhaComQuemFezCadaPasso() {
        c.comCatalogo();
        int doCatalogo = c.atividadesEmOrdem(c.restaurante).size();

        ContagemId contagem = c.contagem.abrir(c.restaurante, "João");
        ListaParaRevisar daMaria = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz, c.feijao, c.sal));
        ListaParaRevisar doPedro = c.listas.enviarLista(c.restaurante, contagem, c.pedro, List.of(c.tomate));
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13"), c.feijao, dec("4"), c.sal, dec("0")));
        c.paginaDeContagem.enviar("tok2", Map.of(c.tomate, dec("77")));
        c.listas.pedirRecontagem(c.restaurante, contagem, doPedro.lista());
        c.paginaDeContagem.enviar("tok3", Map.of(c.tomate, dec("7.7")));
        c.listas.aceitar(c.restaurante, contagem, daMaria.lista());
        c.listas.aceitar(c.restaurante, contagem, doPedro.lista());
        c.contagem.fechar(c.restaurante, contagem);

        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO).cotacao();
        c.rodada.enviar(c.restaurante, cotacao);
        c.relogio.avancar(Duration.ofHours(15));
        c.paginaDeCotacao.responder("tok4", List.of(
                preco(c.arroz, "5.00"), preco(c.feijao, "7.35"), preco(c.tomate, "45.00")));
        c.paginaDeCotacao.responder("tok5", List.of(preco(c.tomate, "50.00")));
        c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti);
        List<PedidoId> pedidos = c.fechamento.gerarPedidos(c.restaurante, cotacao);
        pedidos.forEach(id -> c.fechamento.marcarEnviado(c.restaurante, id));

        List<Atividade> daSemana = c.atividadesEmOrdem(c.restaurante).stream().skip(doCatalogo).toList();
        assertThat(daSemana)
                .extracting(a -> a.autor().tipo(), a -> a.autor().nome(), Atividade::tipo, Atividade::detalhe)
                .containsExactly(
                        tuple(TipoDeAutor.USUARIO, "João", CONTAGEM_ABERTA, "Contagem de 11/10/2026"),
                        tuple(TipoDeAutor.USUARIO, "João", LISTA_CRIADA, "Lista de Maria com 3 itens"),
                        tuple(TipoDeAutor.USUARIO, "João", LISTA_CRIADA, "Lista de Pedro com 1 item"),
                        tuple(TipoDeAutor.FUNCIONARIO, "Maria", LISTA_RECEBIDA, "3 de 3 itens contados"),
                        tuple(TipoDeAutor.FUNCIONARIO, "Pedro", LISTA_RECEBIDA, "1 de 1 item contado"),
                        tuple(TipoDeAutor.USUARIO, "João", RECONTAGEM_PEDIDA,
                                "Lista de Pedro: o link anterior foi encerrado e um novo foi gerado"),
                        tuple(TipoDeAutor.FUNCIONARIO, "Pedro", LISTA_RECEBIDA, "1 de 1 item contado"),
                        tuple(TipoDeAutor.USUARIO, "João", LISTA_ACEITA,
                                "Lista de Maria: 3 quantidades entraram na contagem"),
                        tuple(TipoDeAutor.USUARIO, "João", LISTA_ACEITA,
                                "Lista de Pedro: 1 quantidade entrou na contagem"),
                        tuple(TipoDeAutor.USUARIO, "João", CONTAGEM_FECHADA,
                                "Contagem de 11/10/2026: 4 de 5 itens contados"),
                        tuple(TipoDeAutor.USUARIO, "João", COTACAO_PREPARADA,
                                "3 itens para 2 fornecedores, prazo 13/10/2026 18:00"),
                        tuple(TipoDeAutor.USUARIO, "João", COTACAO_ENVIADA, "Links gerados para 2 fornecedores"),
                        tuple(TipoDeAutor.FORNECEDOR, "Atacado Bom Preço", COTACAO_RESPONDIDA,
                                "3 itens com preço, 0 sem estoque"),
                        tuple(TipoDeAutor.FORNECEDOR, "Hortifruti Silva", COTACAO_RESPONDIDA,
                                "1 item com preço, 0 sem estoque"),
                        tuple(TipoDeAutor.USUARIO, "João", ESCOLHA_TROCADA,
                                "Tomate: Atacado Bom Preço → Hortifruti Silva (− R$ 30,00 sobre a sugestão)"),
                        tuple(TipoDeAutor.USUARIO, "João", PEDIDOS_GERADOS, "2 pedidos, total R$ 244,10; "
                                + "a cotação foi encerrada e os links deixaram de aceitar resposta"),
                        tuple(TipoDeAutor.USUARIO, "João", PEDIDO_ENVIADO, "Pedido para Atacado Bom Preço, R$ 94,10"),
                        tuple(TipoDeAutor.USUARIO, "João", PEDIDO_ENVIADO, "Pedido para Hortifruti Silva, R$ 150,00"));

        assertThat(daSemana.get(12).quando()).isEqualTo(Cenario.DOMINGO.plus(Duration.ofHours(15)));
        assertThat(daSemana.get(3).autor().id()).isEqualTo(c.maria.valor());
        assertThat(daSemana.get(12).autor().id()).isEqualTo(c.atacado.valor());
    }

    @Test
    void respostaComItemEmFaltaEItemEmBrancoContaCadaUm() {
        c.comCatalogo();
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));

        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, "5.00"), naoTem(c.tomate));

        assertThat(c.atividadesEmOrdem(c.restaurante).getLast().detalhe())
                .isEqualTo("1 item com preço, 1 sem estoque, 1 em branco");
    }

    @Test
    void alteracaoRegistraSoOQueMudouENuncaOTelefoneOEmailOuAsObservacoes() {
        c.comCatalogo();
        int antes = c.atividadesEmOrdem(c.restaurante).size();

        c.cadastroDeFornecedores.alterar(c.restaurante, c.hortifruti, "Hortifruti Silva", "(15) 91234-5678",
                "vendas@hortifruti.com.br", "Entrega terça; falar com o Zé no (15) 97777-0000");
        c.cadastroDeItens.alterar(c.restaurante, c.arroz, "Arroz agulhinha", "Grãos", "Câmara seca", dec("25.0"));
        c.cadastroDeFuncionarios.alterar(c.restaurante, c.maria, "Maria Souza", "(15) 98888-7777");

        List<Atividade> novas = c.atividadesEmOrdem(c.restaurante).stream().skip(antes).toList();
        assertThat(novas).extracting(Atividade::tipo, Atividade::detalhe).containsExactly(
                tuple(FORNECEDOR_ALTERADO,
                        "Hortifruti Silva — WhatsApp alterado; e-mail alterado; observações alteradas"),
                tuple(ITEM_ALTERADO,
                        "Arroz agulhinha — local: Despensa → Câmara seca; consumo semanal: 20 → 25"),
                tuple(FUNCIONARIO_ALTERADO, "Maria — nome: Maria → Maria Souza"));
        assertThat(novas).extracting(Atividade::detalhe)
                .noneMatch(d -> d.contains("1234") || d.contains("+55") || d.contains("vendas@")
                        || d.contains("97777") || d.contains("Zé"));
    }

    @Test
    void salvarSemMudarNadaNaoDeixaLinha() {
        c.comCatalogo();
        int antes = c.atividadesEmOrdem(c.restaurante).size();

        c.cadastroDeFornecedores.alterar(c.restaurante, c.atacado, "Atacado Bom Preço", "(15) 3222-1100", "", " ");
        c.cadastroDeItens.alterar(c.restaurante, c.arroz, "Arroz agulhinha", "Grãos", "Despensa", dec("20.00"));
        c.cadastroDeFuncionarios.alterar(c.restaurante, c.pedro, "Pedro", "15977776666");
        c.cadastroDeFornecedores.vincularItem(c.restaurante, c.atacado, c.arroz, "ARR5", dec("5.0"));
        c.cadastroDeFornecedores.desvincularItem(c.restaurante, c.hortifruti, c.arroz);

        assertThat(c.atividadesEmOrdem(c.restaurante)).hasSize(antes);
    }

    @Test
    void desativarDuasVezesRegistraUmaVezEReativarTambem() {
        c.comCatalogo();
        int antes = c.atividadesEmOrdem(c.restaurante).size();

        c.cadastroDeItens.desativar(c.restaurante, c.sal);
        c.cadastroDeItens.desativar(c.restaurante, c.sal);
        c.cadastroDeItens.reativar(c.restaurante, c.sal);
        c.cadastroDeItens.reativar(c.restaurante, c.sal);
        c.cadastroDeFornecedores.desativar(c.restaurante, c.hortifruti);
        c.cadastroDeFuncionarios.desativar(c.restaurante, c.pedro);

        assertThat(c.atividadesEmOrdem(c.restaurante).stream().skip(antes))
                .extracting(Atividade::tipo, Atividade::detalhe).containsExactly(
                        tuple(ITEM_DESATIVADO, "Sal"),
                        tuple(ITEM_REATIVADO, "Sal"),
                        tuple(FORNECEDOR_DESATIVADO, "Hortifruti Silva"),
                        tuple(FUNCIONARIO_DESATIVADO, "Pedro"));
    }

    @Test
    void trocarEmbalagemEDesvincularFicamNaTrilha() {
        c.comCatalogo();
        int antes = c.atividadesEmOrdem(c.restaurante).size();

        c.cadastroDeFornecedores.vincularItem(c.restaurante, c.atacado, c.arroz, null, dec("10"));
        c.cadastroDeFornecedores.desvincularItem(c.restaurante, c.atacado, c.oleo);

        assertThat(c.atividadesEmOrdem(c.restaurante).stream().skip(antes))
                .extracting(Atividade::tipo, Atividade::detalhe).containsExactly(
                        tuple(ITEM_VINCULADO,
                                "Arroz agulhinha em Atacado Bom Preço — embalagem: 5 → 10; código: ARR5 → (vazio)"),
                        tuple(ITEM_DESVINCULADO, "Óleo de soja em Atacado Bom Preço"));
    }

    @Test
    void contagemDiretaRegistraCadaQuantidadeEOQueFoiApagado() {
        c.comCatalogo();
        ContagemId contagem = c.contagem.abrir(c.restaurante, "João");
        int antes = c.atividadesEmOrdem(c.restaurante).size();

        c.contagem.registrar(c.restaurante, contagem, c.arroz, dec("13"));
        c.contagem.registrar(c.restaurante, contagem, c.arroz, dec("13.00"));
        c.contagem.registrar(c.restaurante, contagem, c.arroz, dec("12.5"));
        c.contagem.desfazer(c.restaurante, contagem, c.arroz);
        c.contagem.desfazer(c.restaurante, contagem, c.arroz);

        assertThat(c.atividadesEmOrdem(c.restaurante).stream().skip(antes))
                .extracting(Atividade::tipo, Atividade::detalhe).containsExactly(
                        tuple(QUANTIDADE_REGISTRADA, "Arroz agulhinha: 13 kg"),
                        tuple(QUANTIDADE_REGISTRADA, "Arroz agulhinha: 13 → 12,5 kg"),
                        tuple(QUANTIDADE_LIMPA, "Arroz agulhinha (era 12,5 kg)"));
    }

    @Test
    void desfazerUmaTrocaVoltaParaASugestaoESoRegistraSeHaviaTroca() {
        c.comCatalogo();
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));
        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, "5.00"), preco(c.feijao, "7.35"),
                preco(c.tomate, "45.00"));
        c.fornecedorResponde(cotacao, c.hortifruti, preco(c.tomate, "50.00"));
        int antes = c.atividadesEmOrdem(c.restaurante).size();

        c.painel.desfazerTroca(c.restaurante, cotacao, c.tomate);
        c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.atacado);
        assertThat(c.atividadesEmOrdem(c.restaurante)).as("trocar para quem já é a sugestão não muda nada")
                .hasSize(antes);

        c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti);
        c.painel.desfazerTroca(c.restaurante, cotacao, c.tomate);

        assertThat(c.atividadesEmOrdem(c.restaurante).stream().skip(antes))
                .extracting(Atividade::tipo, Atividade::detalhe).containsExactly(
                        tuple(ESCOLHA_TROCADA,
                                "Tomate: Atacado Bom Preço → Hortifruti Silva (− R$ 30,00 sobre a sugestão)"),
                        tuple(TROCA_DESFEITA, "Tomate voltou para a sugestão: Atacado Bom Preço"));
    }

    @Test
    void entradaFicaNaTrilhaMasATentativaRecusadaNao() {
        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "senha-errada")).isEmpty();
        assertThat(c.autenticacao.entrar("ninguem@restaurante.com.br", "senha-do-joao")).isEmpty();
        assertThat(c.atividadesEmOrdem(c.restaurante)).isEmpty();

        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao")).isPresent();

        assertThat(c.atividadesEmOrdem(c.restaurante))
                .extracting(a -> a.autor().nome(), Atividade::tipo, Atividade::detalhe)
                .containsExactly(tuple("João", ENTRADA, "Entrou com e-mail e senha"));
    }

    @Test
    void acaoRecusadaNaoDeixaLinha() {
        c.comCatalogo();
        ContagemId contagem = c.contagem.abrir(c.restaurante, "João");
        c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz));
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));
        int antes = c.atividadesEmOrdem(c.restaurante).size();

        falhaCom(Erro.DADOS_INVALIDOS, () -> c.cadastroDeItens.cadastrar(c.restaurante, " ", Unidade.KG, null, null,
                dec("1")));
        falhaCom(Erro.LISTA_AGUARDANDO_REVISAO, () -> c.contagem.fechar(c.restaurante, contagem));
        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("99"))));
        falhaCom(Erro.CONTAGEM_JA_ABERTA, () -> c.contagem.abrir(c.restaurante, "João"));

        assertThat(c.atividadesEmOrdem(c.restaurante)).hasSize(antes);
    }

    @Test
    void cadaRestauranteSoVeASuaTrilhaEmNomeDeQuemEstaLogadoNele() {
        c.comCatalogo();
        EstabelecimentoId bistro = c.outroRestaurante();
        ItemId cafe = c.cadastroDeItens.cadastrar(bistro, "Café", Unidade.KG, null, null, dec("3"));
        c.cadastroDeItens.desativar(bistro, cafe);

        assertThat(c.atividadesEmOrdem(bistro))
                .extracting(a -> a.autor().nome(), Atividade::tipo, Atividade::detalhe)
                .containsExactly(
                        tuple("Ana", ITEM_CADASTRADO, "Café (kg), consumo de 3 por semana"),
                        tuple("Ana", ITEM_DESATIVADO, "Café"));
        assertThat(c.atividadesEmOrdem(c.restaurante)).hasSize(14)
                .extracting(Atividade::detalhe).noneMatch(d -> d.contains("Café"));
        assertThat(c.trilha.listar(c.restaurante, null, 1).atividades())
                .extracting(a -> a.autor().nome()).containsOnly("João");
    }

    @Test
    void listaDaMaisRecenteParaAMaisAntigaEmPaginasDeCinquenta() {
        for (int i = 1; i <= 120; i++) {
            c.registro.peloUsuario(c.restaurante, ITEM_CADASTRADO, "item " + i);
        }

        PaginaDaTrilha primeira = c.trilha.listar(c.restaurante, null, 1);
        assertThat(primeira.atividades()).hasSize(50);
        assertThat(primeira.atividades().getFirst().detalhe()).isEqualTo("item 120");
        assertThat(primeira.atividades().getLast().detalhe()).isEqualTo("item 71");
        assertThat(primeira.temAnterior()).isFalse();
        assertThat(primeira.temProxima()).isTrue();

        PaginaDaTrilha terceira = c.trilha.listar(c.restaurante, null, 3);
        assertThat(terceira.atividades()).extracting(Atividade::detalhe).hasSize(20)
                .startsWith("item 20").endsWith("item 1");
        assertThat(terceira.temAnterior()).isTrue();
        assertThat(terceira.temProxima()).isFalse();

        assertThat(c.trilha.listar(c.restaurante, null, 0).pagina()).as("página abaixo de 1 vira a primeira")
                .isEqualTo(1);
        PaginaDaTrilha alemDoFim = c.trilha.listar(c.restaurante, null, 9);
        assertThat(alemDoFim.atividades()).isEmpty();
        assertThat(alemDoFim.temProxima()).isFalse();

        assertThat(c.trilha.recentes(c.restaurante, 3)).extracting(Atividade::detalhe)
                .containsExactly("item 120", "item 119", "item 118");
    }

    @Test
    void mesmoInstanteMantemAOrdemEmQueAconteceu() {
        c.registro.peloUsuario(c.restaurante, CONTAGEM_ABERTA, "primeiro");
        c.registro.peloUsuario(c.restaurante, CONTAGEM_FECHADA, "segundo");
        c.relogio.avancar(Duration.ofMinutes(1));
        c.registro.peloUsuario(c.restaurante, CONTAGEM_ABERTA, "terceiro");

        assertThat(c.trilha.recentes(c.restaurante, 10)).extracting(Atividade::detalhe)
                .containsExactly("terceiro", "segundo", "primeiro");
    }

    @Test
    void filtroPorCategoriaMostraSoOsTiposDela() {
        c.comCatalogo();
        c.contagemFechada(Map.of(c.arroz, "13"));
        c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao");

        assertThat(c.trilha.listar(c.restaurante, CategoriaDeAtividade.CONTAGEM, 1).atividades())
                .extracting(Atividade::tipo)
                .containsExactly(CONTAGEM_FECHADA, QUANTIDADE_REGISTRADA, CONTAGEM_ABERTA);
        assertThat(c.trilha.listar(c.restaurante, CategoriaDeAtividade.ACESSO, 1).atividades())
                .extracting(Atividade::tipo).containsExactly(ENTRADA);
        assertThat(c.trilha.listar(c.restaurante, CategoriaDeAtividade.CADASTRO, 1).atividades())
                .hasSize(14).allMatch(a -> a.tipo().categoria() == CategoriaDeAtividade.CADASTRO);
        assertThat(c.trilha.listar(c.restaurante, CategoriaDeAtividade.PEDIDO, 1).atividades()).isEmpty();
    }

    @Test
    void exportacaoTrazTudoDaCategoriaDoRestauranteDaMaisRecenteParaAMaisAntiga() {
        c.comCatalogo();
        c.contagemFechada(Map.of(c.arroz, "13"));
        EstabelecimentoId bistro = c.outroRestaurante();
        c.cadastroDeItens.cadastrar(bistro, "Café", Unidade.KG, null, null, dec("3"));

        assertThat(c.trilha.exportar(c.restaurante, null)).hasSize(17)
                .extracting(Atividade::detalhe).noneMatch(d -> d.contains("Café"))
                .first().asString().startsWith("Contagem de 11/10/2026: 1 de 5");
        assertThat(c.trilha.exportar(c.restaurante, CategoriaDeAtividade.CONTAGEM)).extracting(Atividade::tipo)
                .containsExactly(CONTAGEM_FECHADA, QUANTIDADE_REGISTRADA, CONTAGEM_ABERTA);
        assertThat(c.trilha.exportar(bistro, null)).extracting(Atividade::detalhe)
                .containsExactly("Café (kg), consumo de 3 por semana");
    }

    @Test
    void baixarOHistoricoFicaNoHistoricoEmNomeDeQuemBaixou() {
        c.comCatalogo();

        c.trilha.exportar(c.restaurante, CategoriaDeAtividade.CADASTRO);
        c.trilha.exportar(c.restaurante, null);

        assertThat(c.trilha.recentes(c.restaurante, 2))
                .extracting(a -> a.autor().nome(), Atividade::tipo, Atividade::detalhe)
                .containsExactly(
                        tuple("João", HISTORICO_EXPORTADO, "15 atividades, todas as áreas"),
                        tuple("João", HISTORICO_EXPORTADO, "14 atividades, área Cadastros"));
    }

    @Test
    void detalheLongoDemaisECortadoSemPerderALinha() {
        String nomeLongo = "Fornecedor " + "x".repeat(150);
        var id = c.cadastroDeFornecedores.cadastrar(c.restaurante, nomeLongo, "(15) 99999-8888", null, null);
        c.cadastroDeFornecedores.alterar(c.restaurante, id, "Fornecedor " + "y".repeat(150), "(15) 99999-8888",
                null, "z".repeat(400));

        Atividade alteracao = c.atividadesEmOrdem(c.restaurante).getLast();
        assertThat(alteracao.tipo()).isEqualTo(TipoDeAtividade.FORNECEDOR_ALTERADO);
        assertThat(alteracao.detalhe()).hasSize(Atividade.TAMANHO_MAXIMO_DO_DETALHE).endsWith("…");
    }
}
