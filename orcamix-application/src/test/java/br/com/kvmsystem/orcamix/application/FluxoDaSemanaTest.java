package br.com.kvmsystem.orcamix.application;

import br.com.kvmsystem.orcamix.application.contagem.ListaParaContar;
import br.com.kvmsystem.orcamix.application.contagem.ListaParaContar.ItemParaContar;
import br.com.kvmsystem.orcamix.application.contagem.ListaParaRevisar;
import br.com.kvmsystem.orcamix.application.cotacao.ConviteDeCotacao;
import br.com.kvmsystem.orcamix.application.cotacao.CotacaoParaResponder;
import br.com.kvmsystem.orcamix.application.cotacao.CotacaoParaResponder.ItemParaCotar;
import br.com.kvmsystem.orcamix.application.cotacao.Painel;
import br.com.kvmsystem.orcamix.application.cotacao.RodadaPreparada;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.pedido.PedidoParaEnviar;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.comparacao.Escolha;
import br.com.kvmsystem.orcamix.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.orcamix.domain.comparacao.ResumoCompra;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.naoTem;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * A semana do restaurante de ponta a ponta, só pelos casos de uso: contagem
 * dividida entre os funcionários, cotação respondida pela página do
 * fornecedor, comparação, troca por qualidade e pedido.
 */
class FluxoDaSemanaTest {

    private final Cenario c = new Cenario().comCatalogo();

    @Test
    void semanaCompleta() {
        // 1. contagem dividida: a Maria conta a despensa, o Pedro a câmara fria; o óleo fica sem contar
        ContagemId contagem = c.contagem.abrir(c.restaurante, "João");
        ListaParaRevisar daMaria = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz, c.feijao, c.sal));
        ListaParaRevisar doPedro = c.listas.enviarLista(c.restaurante, contagem, c.pedro, List.of(c.tomate));
        assertThat(daMaria.linkWhatsapp().toString()).startsWith("https://wa.me/5515988887777?text=");

        // a Maria abre o link no celular: só os itens dela, sem consumo nem preço
        ListaParaContar paginaDaMaria = c.paginaDeContagem.abrir("tok1");
        assertThat(paginaDaMaria.nomeFuncionario()).isEqualTo("Maria");
        assertThat(paginaDaMaria.itens()).extracting(ItemParaContar::descricao)
                .containsExactly("Arroz agulhinha", "Feijão carioca", "Sal");
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13"), c.feijao, dec("4"), c.sal, dec("0")));

        // enviou, o link fechou: a Maria não vê mais a lista nem o que digitou
        assertThat(c.paginaDeContagem.abrir("tok1").itens()).isEmpty();

        // o Pedro digita 77 caixas; o João estranha e pede recontagem, que vai por um link novo
        c.paginaDeContagem.enviar("tok2", Map.of(c.tomate, dec("77")));
        ListaParaRevisar recontagem = c.listas.pedirRecontagem(c.restaurante, contagem, doPedro.lista());
        assertThat(recontagem.linkWhatsapp().toString()).contains("tok3");
        c.paginaDeContagem.enviar("tok3", Map.of(c.tomate, dec("7.7")));

        // o João revisa e aceita as duas; aí as quantidades entram na contagem
        assertThat(c.listas.listas(c.restaurante, contagem)).extracting(ListaParaRevisar::status)
                .containsOnly(StatusListaDeContagem.RECEBIDA);
        c.listas.aceitar(c.restaurante, contagem, daMaria.lista());
        c.listas.aceitar(c.restaurante, contagem, doPedro.lista());
        c.contagem.fechar(c.restaurante, contagem);

        // 2 e 3. necessidade e rodada por fornecedor
        RodadaPreparada rodada = c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO);
        CotacaoId cotacao = rodada.cotacao();
        assertThat(rodada.quantidadeFornecedores()).isEqualTo(2);
        assertThat(rodada.quantidadeItens()).isEqualTo(3);
        assertThat(rodada.itensSemContagem()).extracting(Item::descricao).containsExactly("Óleo de soja");
        assertThat(rodada.itensSemFornecedor()).extracting(Item::descricao).containsExactly("Sal");

        // 4. um link por fornecedor, em ordem alfabética
        List<ConviteDeCotacao> convites = c.rodada.enviar(c.restaurante, cotacao);
        assertThat(convites).extracting(ConviteDeCotacao::nomeFornecedor)
                .containsExactly("Atacado Bom Preço", "Hortifruti Silva");
        assertThat(convites.getFirst().linkCotacao()).hasToString("https://orcamix.teste/c/tok4");
        assertThat(convites.getFirst().linkWhatsapp().toString()).startsWith("https://wa.me/551532221100?text=");

        // 5. o atacado abre a página: só os itens dele, com a quantidade já na embalagem dele
        CotacaoParaResponder paginaDoAtacado = c.paginaDeCotacao.abrir("tok4");
        assertThat(paginaDoAtacado.nomeEstabelecimento()).isEqualTo("Restaurante do João");
        assertThat(paginaDoAtacado.itens())
                .extracting(ItemParaCotar::descricao, i -> i.quantidade().toPlainString())
                .containsExactly(tuple("Arroz agulhinha", "10"), tuple("Feijão carioca", "6"), tuple("Tomate", "4"));
        assertThat(c.paginaDeCotacao.abrir("tok5").itens())
                .extracting(ItemParaCotar::descricao, i -> i.quantidade().toPlainString())
                .containsExactly(tuple("Tomate", "3"));

        c.relogio.avancar(Duration.ofHours(15));
        c.paginaDeCotacao.responder("tok4", List.of(
                preco(c.arroz, "5.00"), preco(c.feijao, "7.35"), preco(c.tomate, "45.00")));
        c.paginaDeCotacao.responder("tok5", List.of(preco(c.tomate, "50.00")));

        // 6. comparação: tomate vai para o atacado (menor por caixa), mas sai mais caro no total
        Painel painel = c.painel.montar(c.restaurante, cotacao);
        assertThat(painel.fornecedoresQueResponderam()).isEqualTo(2);
        assertThat(painel.comparacao().escolhas())
                .extracting(Escolha::item, Escolha::fornecedor)
                .containsExactly(tuple(c.arroz, c.atacado), tuple(c.feijao, c.atacado), tuple(c.tomate, c.atacado));
        assertThat(painel.comparacao().resumo().total()).isEqualTo(dec("274.10"));
        assertThat(painel.comparacao().economiaNoTotal(c.tomate)).hasValueSatisfying(aviso -> {
            assertThat(aviso.alternativa().fornecedor()).isEqualTo(c.hortifruti);
            assertThat(aviso.economia()).isEqualTo(dec("30.00"));
        });

        // 7. o João troca o tomate para o hortifruti
        painel = c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti);
        ResumoCompra resumo = painel.comparacao().resumo();
        assertThat(resumo.total()).isEqualTo(dec("244.10"));
        assertThat(resumo.diferencaParaSugestao()).isEqualTo(dec("-30.00"));

        // 8. pedidos; os links dos fornecedores deixam de aceitar resposta
        List<PedidoId> pedidos = c.fechamento.gerarPedidos(c.restaurante, cotacao);
        assertThat(pedidos).hasSize(2);
        assertThat(c.rodada.emAndamento(c.restaurante)).isEmpty();
        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeCotacao.abrir("tok4"));

        PedidoParaEnviar doAtacado = c.fechamento.paraEnviar(c.restaurante, pedidos.get(0));
        assertThat(doAtacado.total()).isEqualTo(dec("94.10"));
        assertThat(doAtacado.texto())
                .contains("• 10 kg Arroz agulhinha", "• 6 kg Feijão carioca")
                .doesNotContain("R$", "Tomate");
        assertThat(c.fechamento.paraEnviar(c.restaurante, pedidos.get(1)).texto()).contains("• 3 cx Tomate");

        // o pedido saiu na segunda de manhã; os preços cotados viram histórico
        pedidos.forEach(id -> c.fechamento.marcarEnviado(c.restaurante, id));
        LocalDate segunda = LocalDate.of(2026, 10, 12);
        assertThat(c.banco.historico.todos(c.restaurante)).containsExactlyInAnyOrder(
                new HistoricoPreco(c.arroz, c.atacado, dec("5.00"), segunda),
                new HistoricoPreco(c.feijao, c.atacado, dec("7.35"), segunda),
                new HistoricoPreco(c.tomate, c.hortifruti, dec("50.00"), segunda));
    }

    @Test
    void naSemanaSeguinteQuemNaoRespondeEntraComOUltimoPrecoPraticado() {
        semanaSimples();

        c.relogio.avancar(Duration.ofDays(7));
        ContagemId contagem = c.contagemFechada(Map.of(
                c.arroz, "13", c.feijao, "4", c.tomate, "7.7", c.oleo, "6", c.sal, "2"));
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO.plus(Duration.ofDays(7))).cotacao();
        c.rodada.enviar(c.restaurante, cotacao);

        // só o atacado responde, e está sem tomate
        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, "5.20"), preco(c.feijao, "7.35"), naoTem(c.tomate));

        Painel painel = c.painel.montar(c.restaurante, cotacao);
        assertThat(painel.comparacao().escolha(c.tomate)).hasValueSatisfying(tomate -> {
            assertThat(tomate.fornecedor()).isEqualTo(c.hortifruti);
            assertThat(tomate.origem()).isEqualTo(OrigemPreco.ESTIMADO);
            assertThat(tomate.precoUnitario()).isEqualTo(dec("50.00"));
        });
        assertThat(painel.comparacao().resumo().contemEstimativa()).isTrue();
        assertThat(painel.comparacao().resumoDoFornecedor(c.hortifruti).orElseThrow().respondeu()).isFalse();
        assertThat(painel.fornecedoresQueResponderam()).isEqualTo(1);
    }

    /** Semana 1 sem trocas: tomate comprado do hortifruti a 50,00 a caixa. */
    private void semanaSimples() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));
        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, "5.00"), preco(c.feijao, "7.35"), naoTem(c.tomate));
        c.fornecedorResponde(cotacao, c.hortifruti, preco(c.tomate, "50.00"));
        c.fechamento.gerarPedidos(c.restaurante, cotacao).forEach(id -> c.fechamento.marcarEnviado(c.restaurante, id));
    }
}
