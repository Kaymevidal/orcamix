package br.com.kvmsystem.orcamix.application;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Um restaurante nunca vê nem mexe em dado de outro. O João tem o catálogo
 * padrão; a Ana, do Bistrô, tem a conta dela e tenta alcançar os dados do João
 * usando os ids dele — como faria alguém que adivinhasse ou copiasse um id.
 */
class IsolamentoEntreRestaurantesTest {

    private final Cenario c = new Cenario().comCatalogo();
    private EstabelecimentoId ana;

    @BeforeEach
    void contaDaAna() {
        ana = c.outroRestaurante();
    }

    @Test
    void anaNaoVeOCadastroDoJoao() {
        assertThat(c.cadastroDeItens.listarAtivos(ana)).isEmpty();
        assertThat(c.cadastroDeFornecedores.listarAtivos(ana)).isEmpty();
        assertThat(c.cadastroDeFuncionarios.listarAtivos(ana)).isEmpty();
        assertThat(c.cadastroDeFornecedores.itensDoFornecedor(ana, c.atacado)).isEmpty();
    }

    @Test
    void anaNaoAlteraNemDesativaCadastroDoJoao() {
        falhaCom(Erro.ITEM_NAO_ENCONTRADO, () -> c.cadastroDeItens.desativar(ana, c.arroz));
        falhaCom(Erro.ITEM_NAO_ENCONTRADO,
                () -> c.cadastroDeItens.alterar(ana, c.arroz, "Arroz da Ana", null, null, dec("1")));
        falhaCom(Erro.FORNECEDOR_NAO_ENCONTRADO, () -> c.cadastroDeFornecedores.desativar(ana, c.atacado));
        falhaCom(Erro.FUNCIONARIO_NAO_ENCONTRADO, () -> c.cadastroDeFuncionarios.desativar(ana, c.maria));

        assertThat(c.cadastroDeItens.listarAtivos(c.restaurante)).extracting(item -> item.descricao())
                .contains("Arroz agulhinha");
    }

    @Test
    void anaNaoMisturaODelaComODoJoao() {
        FornecedorId fornecedorDaAna = c.cadastroDeFornecedores.cadastrar(ana, "Empório", "(11) 3333-4444", null, null);
        ItemId itemDaAna = c.cadastroDeItens.cadastrar(ana, "Azeite", Unidade.L, null, null, dec("2"));
        ContagemId contagemDaAna = c.contagem.abrir(ana, "Ana");

        falhaCom(Erro.ITEM_NAO_ENCONTRADO,
                () -> c.cadastroDeFornecedores.vincularItem(ana, fornecedorDaAna, c.arroz, null, dec("1")));
        falhaCom(Erro.FORNECEDOR_NAO_ENCONTRADO,
                () -> c.cadastroDeFornecedores.vincularItem(ana, c.atacado, itemDaAna, null, dec("1")));
        falhaCom(Erro.FUNCIONARIO_NAO_ENCONTRADO,
                () -> c.listas.enviarLista(ana, contagemDaAna, c.maria, List.of(itemDaAna)));
        falhaCom(Erro.ITEM_NAO_ENCONTRADO,
                () -> c.contagem.registrar(ana, contagemDaAna, c.arroz, dec("1")));
    }

    @Test
    void contagemECotacaoDeUmNaoTravamNemAparecemParaOOutro() {
        ContagemId contagemDoJoao = c.contagem.abrir(c.restaurante, "João");

        assertThat(c.contagem.contagemAberta(ana)).isEmpty();
        ContagemId contagemDaAna = c.contagem.abrir(ana, "Ana");
        assertThat(contagemDaAna).isNotEqualTo(contagemDoJoao);

        falhaCom(Erro.CONTAGEM_NAO_ENCONTRADA, () -> c.contagem.fechar(ana, contagemDoJoao));
        falhaCom(Erro.CONTAGEM_NAO_ENCONTRADA, () -> c.contagem.necessidade(ana, contagemDoJoao));
        falhaCom(Erro.CONTAGEM_NAO_ENCONTRADA, () -> c.listas.listas(ana, contagemDoJoao));
    }

    @Test
    void anaNaoAlcancaCotacaoNemPedidoDoJoao() {
        CotacaoId cotacaoDoJoao = c.rodadaEnviada(Map.of(c.arroz, "13"));
        c.fornecedorResponde(cotacaoDoJoao, c.atacado, preco(c.arroz, "5.00"));

        assertThat(c.rodada.emAndamento(ana)).isEmpty();
        falhaCom(Erro.COTACAO_NAO_ENCONTRADA, () -> c.painel.montar(ana, cotacaoDoJoao));
        falhaCom(Erro.COTACAO_NAO_ENCONTRADA, () -> c.rodada.convites(ana, cotacaoDoJoao));
        falhaCom(Erro.COTACAO_NAO_ENCONTRADA, () -> c.fechamento.gerarPedidos(ana, cotacaoDoJoao));

        PedidoId pedidoDoJoao = c.fechamento.gerarPedidos(c.restaurante, cotacaoDoJoao).getFirst();
        falhaCom(Erro.PEDIDO_NAO_ENCONTRADO, () -> c.fechamento.paraEnviar(ana, pedidoDoJoao));
        falhaCom(Erro.PEDIDO_NAO_ENCONTRADO, () -> c.fechamento.marcarEnviado(ana, pedidoDoJoao));
        assertThat(c.fechamento.pedidosDaCotacao(ana, cotacaoDoJoao)).isEmpty();
    }

    @Test
    void historicoDePrecoDoJoaoNaoViraEstimativaDaAna() {
        CotacaoId cotacaoDoJoao = c.rodadaEnviada(Map.of(c.tomate, "7.7"));
        c.fornecedorResponde(cotacaoDoJoao, c.hortifruti, preco(c.tomate, "50.00"));
        c.fechamento.gerarPedidos(c.restaurante, cotacaoDoJoao)
                .forEach(id -> c.fechamento.marcarEnviado(c.restaurante, id));

        assertThat(c.banco.historico.todos(c.restaurante)).hasSize(1);
        assertThat(c.banco.historico.todos(ana)).isEmpty();
    }

    @Test
    void paginaPorLinkMostraORestauranteDonoDoLink() {
        CotacaoId cotacaoDoJoao = c.rodadaEnviada(Map.of(c.arroz, "13"));

        FornecedorId fornecedorDaAna = c.cadastroDeFornecedores.cadastrar(ana, "Empório", "(11) 3333-4444", null, null);
        ItemId azeite = c.cadastroDeItens.cadastrar(ana, "Azeite", Unidade.L, null, null, dec("2"));
        c.cadastroDeFornecedores.vincularItem(ana, fornecedorDaAna, azeite, null, dec("1"));
        ContagemId contagemDaAna = c.contagem.abrir(ana, "Ana");
        c.contagem.registrar(ana, contagemDaAna, azeite, dec("0"));
        c.contagem.fechar(ana, contagemDaAna);
        CotacaoId cotacaoDaAna = c.rodada.preparar(ana, contagemDaAna, Cenario.PRAZO).cotacao();
        c.rodada.enviar(ana, cotacaoDaAna);

        String tokenDoJoao = c.tokenDe(cotacaoDoJoao, c.atacado);
        assertThat(c.paginaDeCotacao.abrir(tokenDoJoao).nomeEstabelecimento()).isEqualTo("Restaurante do João");
        String linkDaAna = c.rodada.convites(ana, cotacaoDaAna).getFirst().linkCotacao().toString();
        String tokenDaAna = linkDaAna.substring(linkDaAna.lastIndexOf('/') + 1);
        assertThat(c.paginaDeCotacao.abrir(tokenDaAna).nomeEstabelecimento()).isEqualTo("Bistrô da Ana");
        assertThat(c.paginaDeCotacao.abrir(tokenDaAna).itens()).extracting(item -> item.descricao())
                .containsExactly("Azeite");
    }
}
