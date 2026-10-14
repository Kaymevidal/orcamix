package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.AtividadeId;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusContagem;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoItem;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoItem;
import br.com.kvmsystem.orcamix.domain.pedido.StatusPedido;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.naoTem;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

/**
 * O que foi gravado volta igual: campo a campo, com a escala dos números, a
 * ordem das coisas e os links. Os casos de uso já passam por aqui nos testes
 * de orcamix-application; estes olham o que ficou no banco.
 */
class FidelidadeDosRepositoriosTest {

    private final Cenario c = new Cenario().comCatalogo();
    private final EstabelecimentoId r = c.restaurante;

    @Test
    void contagemComListasEmCadaEstado() {
        ContagemId id = c.contagem.abrir(r, "João");
        c.contagem.registrar(r, id, c.sal, dec("1.50"));
        c.listas.enviarLista(r, id, c.maria, List.of(c.feijao, c.arroz));
        c.listas.enviarLista(r, id, c.pedro, List.of(c.tomate, c.oleo));
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));

        Contagem contagem = c.banco.contagens.findById(r, id).orElseThrow();

        assertThat(contagem.data()).isEqualTo(LocalDate.of(2026, 10, 11));
        assertThat(contagem.responsavel()).isEqualTo("João");
        assertThat(contagem.status()).isEqualTo(StatusContagem.ABERTA);
        assertThat(contagem.estoqueContado()).containsOnly(entry(c.sal, dec("1.50")));

        ListaDeContagem daMaria = contagem.listaPorToken("tok1").orElseThrow();
        assertThat(daMaria.funcionario()).isEqualTo(c.maria);
        assertThat(daMaria.itens()).containsExactly(c.feijao, c.arroz);
        assertThat(daMaria.status()).isEqualTo(StatusListaDeContagem.RECEBIDA);
        assertThat(daMaria.quantidadesInformadas()).containsOnly(entry(c.arroz, dec("13")));
        assertThat(daMaria.recebidaEm()).contains(Cenario.DOMINGO);
        assertThat(daMaria.itensSemQuantidade()).containsExactly(c.feijao);

        ListaDeContagem doPedro = contagem.listaPorToken("tok2").orElseThrow();
        assertThat(doPedro.funcionario()).isEqualTo(c.pedro);
        assertThat(doPedro.itens()).containsExactly(c.tomate, c.oleo);
        assertThat(doPedro.status()).isEqualTo(StatusListaDeContagem.ENVIADA);
        assertThat(doPedro.recebidaEm()).isEmpty();
        assertThat(doPedro.quantidadesInformadas()).isEmpty();

        assertThat(contagem.listas()).extracting(ListaDeContagem::token).containsExactly("tok1", "tok2");
        assertThat(c.banco.contagens.findAberta(r)).hasValueSatisfying(aberta -> assertThat(aberta.id()).isEqualTo(id));
    }

    @Test
    void tokenDeListaAchaARestauranteDonoEContagem() {
        ContagemId id = c.contagem.abrir(r, "João");
        c.listas.enviarLista(r, id, c.maria, List.of(c.arroz));
        c.outroRestaurante();

        assertThat(c.banco.contagens.findByTokenDeLista("tok1")).hasValueSatisfying(achada -> {
            assertThat(achada.estabelecimento()).isEqualTo(r);
            assertThat(achada.valor().id()).isEqualTo(id);
        });
        assertThat(c.banco.contagens.findByTokenDeLista("nao-existe")).isEmpty();
    }

    @Test
    void recontagemInvalidaOLinkAntigoELimpaAsQuantidades() {
        ContagemId id = c.contagem.abrir(r, "João");
        c.listas.enviarLista(r, id, c.maria, List.of(c.arroz));
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));
        ListaDeContagemId lista = c.banco.contagens.findById(r, id).orElseThrow()
                .listaPorToken("tok1").orElseThrow().id();

        c.listas.pedirRecontagem(r, id, lista);

        assertThat(c.banco.contagens.findByTokenDeLista("tok1")).isEmpty();
        ListaDeContagem recontar = c.banco.contagens.findById(r, id).orElseThrow().lista(lista).orElseThrow();
        assertThat(recontar.token()).isEqualTo("tok2");
        assertThat(recontar.status()).isEqualTo(StatusListaDeContagem.ENVIADA);
        assertThat(recontar.quantidadesInformadas()).isEmpty();
        assertThat(recontar.recebidaEm()).isEmpty();
    }

    @Test
    void cotacaoComRespostasETrocasDoPainel() {
        CotacaoId id = c.rodadaEnviada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));
        c.fornecedorResponde(id, c.atacado, preco(c.arroz, "5.00"), naoTem(c.feijao), preco(c.tomate, "45.00"));
        c.fornecedorResponde(id, c.hortifruti, preco(c.tomate, "50.00"));
        c.painel.trocarFornecedor(r, id, c.tomate, c.hortifruti);

        Cotacao cotacao = c.banco.cotacoes.findById(r, id).orElseThrow();

        assertThat(cotacao.status()).isEqualTo(StatusCotacao.PARCIAL);
        assertThat(cotacao.dataAbertura()).isEqualTo(Cenario.DOMINGO);
        assertThat(cotacao.prazoLimite()).isEqualTo(Cenario.PRAZO);
        assertThat(cotacao.escolhasManuais()).containsOnly(entry(c.tomate, c.hortifruti));
        assertThat(cotacao.fornecedores()).extracting(CotacaoFornecedor::fornecedor)
                .containsExactly(c.atacado, c.hortifruti);
        assertThat(cotacao.quantidadeQueResponderam()).isEqualTo(2);

        CotacaoFornecedor atacado = cotacao.fornecedor(c.atacado).orElseThrow();
        assertThat(atacado.token()).isPresent();
        assertThat(atacado.respondidaEm()).contains(Cenario.DOMINGO);
        CotacaoItem arroz = item(atacado, c.arroz);
        assertThat(arroz.situacao()).isEqualTo(SituacaoOferta.COTADA);
        assertThat(arroz.precoUnitario()).isEqualTo(dec("5.00"));
        assertThat(arroz.quantidadeSolicitada()).isEqualByComparingTo("10");
        CotacaoItem feijao = item(atacado, c.feijao);
        assertThat(feijao.situacao()).isEqualTo(SituacaoOferta.INDISPONIVEL);
        assertThat(feijao.precoUnitario()).isNull();
        assertThat(item(atacado, c.tomate).precoUnitario()).isEqualTo(dec("45.00"));

        CotacaoFornecedor hortifruti = cotacao.fornecedor(c.hortifruti).orElseThrow();
        assertThat(hortifruti.itens()).singleElement().satisfies(tomate -> {
            assertThat(tomate.situacao()).isEqualTo(SituacaoOferta.COTADA);
            assertThat(tomate.precoUnitario()).isEqualTo(dec("50.00"));
        });

        assertThat(c.banco.cotacoes.findEmAndamento(r)).hasValueSatisfying(andamento ->
                assertThat(andamento.id()).isEqualTo(id));
        assertThat(c.banco.cotacoes.findByToken(atacado.token().orElseThrow())).hasValueSatisfying(achada -> {
            assertThat(achada.estabelecimento()).isEqualTo(r);
            assertThat(achada.valor().id()).isEqualTo(id);
        });
        assertThat(c.banco.cotacoes.findByToken("nao-existe")).isEmpty();
    }

    private static CotacaoItem item(CotacaoFornecedor parte, ItemId item) {
        return parte.itens().stream().filter(candidato -> candidato.item().equals(item)).findFirst().orElseThrow();
    }

    @Test
    void pedidoGuardaOPrecoCongeladoEMudaDeStatus() {
        CotacaoId id = c.rodadaEnviada(Map.of(c.arroz, "13", c.tomate, "7.7"));
        c.fornecedorResponde(id, c.atacado, preco(c.arroz, "5.00"), preco(c.tomate, "45.00"));
        List<PedidoId> gerados = c.fechamento.gerarPedidos(r, id);

        Pedido pedido = c.banco.pedidos.findById(r, gerados.getFirst()).orElseThrow();

        assertThat(pedido.cotacao()).isEqualTo(id);
        assertThat(pedido.fornecedor()).isEqualTo(c.atacado);
        assertThat(pedido.status()).isEqualTo(StatusPedido.RASCUNHO);
        assertThat(pedido.itens()).extracting(PedidoItem::item).containsExactlyInAnyOrder(c.arroz, c.tomate);
        assertThat(pedido.itens()).allSatisfy(item -> assertThat(item.origem()).isEqualTo(OrigemPreco.COTADO));
        assertThat(pedido.itens().stream().filter(i -> i.item().equals(c.arroz)).findFirst().orElseThrow()
                .precoUnitario()).isEqualTo(dec("5.00"));
        assertThat(pedido.total()).isEqualTo(dec("230.00"));
        assertThat(c.banco.pedidos.findByCotacao(r, id)).hasSize(1);

        c.fechamento.marcarEnviado(r, pedido.id());

        assertThat(c.banco.pedidos.findById(r, pedido.id()).orElseThrow().status()).isEqualTo(StatusPedido.ENVIADO);
        assertThat(c.banco.cotacoes.findById(r, id).orElseThrow().status()).isEqualTo(StatusCotacao.FECHADA);
    }

    @Test
    void ultimoPrecoNaMesmaDataVaiParaOUltimoRegistrado() {
        LocalDate dia = LocalDate.of(2026, 10, 4);
        c.banco.historico.save(r, new HistoricoPreco(c.tomate, c.hortifruti, dec("50.00"), dia));
        c.banco.historico.save(r, new HistoricoPreco(c.tomate, c.hortifruti, dec("52.00"), dia));
        c.banco.historico.save(r, new HistoricoPreco(c.tomate, c.hortifruti, dec("40.00"), dia.minusDays(3)));

        assertThat(c.banco.historico.findUltimoPreco(r, c.tomate, c.hortifruti)).contains(dec("52.00"));
        assertThat(c.banco.historico.findUltimoPreco(r, c.tomate, c.atacado)).isEmpty();
        assertThat(c.banco.historico.findUltimoPreco(c.outroRestaurante(), c.tomate, c.hortifruti)).isEmpty();
    }

    @Test
    void atividadeVoltaCampoACampoComAcentoEInstanteExato() {
        Instant quando = Instant.parse("2026-10-12T11:30:15.123456Z");
        Atividade gravada = new Atividade(AtividadeId.novo(), quando, Autor.fornecedor(c.atacado, "Atacado Bom Preço"),
                TipoDeAtividade.COTACAO_RESPONDIDA, "Feijão: 7,35 → 7,50 — “ok” 😀");
        c.banco.atividades.add(r, gravada);

        assertThat(c.banco.atividades.findRecentes(r, Set.of(TipoDeAtividade.COTACAO_RESPONDIDA), 10, 0))
                .containsExactly(gravada);
        assertThat(c.banco.atividades.findRecentes(r, Set.of(TipoDeAtividade.ENTRADA), 10, 0)).isEmpty();
        assertThat(c.banco.atividades.findRecentes(c.outroRestaurante(), Set.of(), 10, 0)).isEmpty();
    }

    @Test
    void atividadeEMudancaSaoGravadasJuntasOuNenhuma() {
        int antes = c.atividadesEmOrdem(r).size();
        assertThatThrownBy(() -> c.banco.transacao.runInTransaction(() -> {
            c.registro.peloUsuario(r, TipoDeAtividade.ITEM_DESATIVADO, "Sal");
            throw new IllegalStateException("falha depois de registrar");
        })).hasMessage("falha depois de registrar");
        assertThat(c.atividadesEmOrdem(r)).hasSize(antes);

        // sem ninguém logado no restaurante não há autor: o cadastro inteiro é desfeito
        EstabelecimentoId semSessao = c.contas.criarConta("Sem sessão", Cenario.FUSO, "Zé", "ze@teste.com.br",
                "senha-do-ze");
        assertThatThrownBy(() -> c.cadastroDeItens.cadastrar(semSessao, "Café", Unidade.KG, null, null, dec("1")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(c.banco.itens.findAll(semSessao)).isEmpty();
        assertThat(c.atividadesEmOrdem(semSessao)).isEmpty();
    }

    @Test
    void trilhaOrdenaPeloInstanteMesmoGravadaForaDeOrdem() {
        Instant segunda = Instant.parse("2026-10-12T12:00:00Z");
        Autor joao = c.sessao.autorNo(r);
        c.banco.atividades.add(r, new Atividade(AtividadeId.novo(), segunda, joao, TipoDeAtividade.ENTRADA, "b"));
        c.banco.atividades.add(r, new Atividade(AtividadeId.novo(), segunda.minusSeconds(60), joao,
                TipoDeAtividade.ENTRADA, "a"));
        c.banco.atividades.add(r, new Atividade(AtividadeId.novo(), segunda, joao, TipoDeAtividade.ENTRADA, "c"));

        assertThat(c.banco.atividades.findRecentes(r, Set.of(TipoDeAtividade.ENTRADA), 10, 0))
                .extracting(Atividade::detalhe).containsExactly("c", "b", "a");
        assertThat(c.banco.atividades.findRecentes(r, Set.of(TipoDeAtividade.ENTRADA), 1, 1))
                .extracting(Atividade::detalhe).containsExactly("b");
    }
}
