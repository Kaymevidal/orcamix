package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import org.junit.jupiter.api.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class RodadaDeCotacaoTest {

    private final Cenario c = new Cenario().comCatalogo();

    private ContagemId contagemPadrao() {
        return c.contagemFechada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));
    }

    @Test
    void naoPreparaComContagemAberta() {
        ContagemId aberta = c.contagem.abrir(c.restaurante, "João");
        c.contagem.registrar(c.restaurante, aberta, c.arroz, dec("1"));

        falhaCom(Erro.CONTAGEM_AINDA_ABERTA, () -> c.rodada.preparar(c.restaurante, aberta, Cenario.PRAZO));
    }

    @Test
    void soUmaCotacaoEmAndamentoPorVez() {
        c.rodada.preparar(c.restaurante, contagemPadrao(), Cenario.PRAZO);
        ContagemId outra = c.contagemFechada(Map.of(c.arroz, "0"));

        falhaCom(Erro.COTACAO_EM_ANDAMENTO, () -> c.rodada.preparar(c.restaurante, outra, Cenario.PRAZO));
    }

    @Test
    void estoqueCheioNaoTemNadaACotar() {
        ContagemId contagem = c.contagemFechada(Map.of(c.arroz, "30", c.feijao, "10"));

        falhaCom(Erro.NADA_A_COTAR, () -> c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO));
    }

    @Test
    void soItensSemFornecedorNaoViramCotacao() {
        ContagemId contagem = c.contagemFechada(Map.of(c.sal, "0"));

        falhaCom(Erro.ITENS_SEM_FORNECEDOR, () -> c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO));
    }

    @Test
    void prazoPrecisaSerNoFuturo() {
        ContagemId contagem = contagemPadrao();

        falhaCom(Erro.PRAZO_INVALIDO, () -> c.rodada.preparar(c.restaurante, contagem, Cenario.DOMINGO.minusSeconds(1)));
        falhaCom(Erro.PRAZO_INVALIDO, () -> c.rodada.preparar(c.restaurante, contagem, null));
    }

    @Test
    void naoEnviaRascunhoComPrazoJaVencido() {
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagemPadrao(), Cenario.PRAZO).cotacao();
        c.relogio.avancar(Duration.ofDays(3));

        falhaCom(Erro.PRAZO_INVALIDO, () -> c.rodada.enviar(c.restaurante, cotacao));
        assertThat(c.banco.cotacoes.findById(c.restaurante, cotacao).orElseThrow().status()).isEqualTo(StatusCotacao.RASCUNHO);
    }

    @Test
    void fornecedorDesativadoFicaForaDaRodada() {
        c.cadastroDeFornecedores.desativar(c.restaurante, c.hortifruti);

        RodadaPreparada rodada = c.rodada.preparar(c.restaurante, contagemPadrao(), Cenario.PRAZO);

        assertThat(rodada.quantidadeFornecedores()).isEqualTo(1);
    }

    @Test
    void enviarGeraUmLinkPorFornecedor() {
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagemPadrao(), Cenario.PRAZO).cotacao();

        List<ConviteDeCotacao> convites = c.rodada.enviar(c.restaurante, cotacao);

        assertThat(convites).extracting(convite -> convite.linkCotacao().toString())
                .containsExactly("https://orcamix.teste/c/tok1", "https://orcamix.teste/c/tok2");
        assertThat(convites).extracting(ConviteDeCotacao::respondeu).containsOnly(false);
        assertThat(c.banco.cotacoes.findById(c.restaurante, cotacao).orElseThrow().status()).isEqualTo(StatusCotacao.ENVIADA);
    }

    @Test
    void naoEnviaDuasVezes() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13"));

        falhaCom(Erro.COTACAO_JA_ENVIADA, () -> c.rodada.enviar(c.restaurante, cotacao));
    }

    @Test
    void reenviarLinksSoDepoisDeEnviarEMostraQuemRespondeu() {
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagemPadrao(), Cenario.PRAZO).cotacao();
        falhaCom(Erro.COTACAO_NAO_ENVIADA, () -> c.rodada.convites(c.restaurante, cotacao));

        c.rodada.enviar(c.restaurante, cotacao);
        c.fornecedorResponde(cotacao, c.hortifruti, preco(c.tomate, "50"));

        assertThat(c.rodada.convites(c.restaurante, cotacao))
                .extracting(ConviteDeCotacao::nomeFornecedor, ConviteDeCotacao::respondeu)
                .containsExactly(
                        tuple("Atacado Bom Preço", false),
                        tuple("Hortifruti Silva", true));
    }

    @Test
    void mensagemDoConviteTemLinkEPrazo() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));

        ConviteDeCotacao doAtacado = c.rodada.convites(c.restaurante, cotacao).getFirst();
        String texto = URLDecoder.decode(doAtacado.linkWhatsapp().getRawQuery().substring("text=".length()),
                StandardCharsets.UTF_8);

        assertThat(texto).isEqualTo("""
                Olá, Atacado Bom Preço! Aqui é do Restaurante do João.
                Segue o link da nossa cotação desta semana (3 itens):
                https://orcamix.teste/c/tok1
                É só abrir, preencher os preços e enviar. Prazo: 13/10 às 18:00.""");
    }

    @Test
    void cotacaoSemRespostaNaoTrancaAContaCancelaEDeixaCotarDeNovo() {
        ContagemId contagem = contagemPadrao();
        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO).cotacao();
        c.rodada.enviar(c.restaurante, cotacao);
        String token = c.tokenDe(cotacao, c.hortifruti);

        c.rodada.cancelar(c.restaurante, cotacao);

        assertThat(c.rodada.emAndamento(c.restaurante)).isEmpty();
        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeCotacao.abrir(token));
        assertThat(c.andamento.situacao(c.restaurante).etapa())
                .isEqualTo(AndamentoDaSemana.Etapa.PRONTA_PARA_COTAR);
        falhaCom(Erro.COTACAO_CANCELADA, () -> c.rodada.cancelar(c.restaurante, cotacao));
        falhaCom(Erro.COTACAO_CANCELADA, () -> c.fechamento.gerarPedidos(c.restaurante, cotacao));
        falhaCom(Erro.COTACAO_CANCELADA, () -> c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.atacado));
        assertThat(c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO).cotacao()).isNotEqualTo(cotacao);
        assertThat(c.atividadesEmOrdem(c.restaurante)).extracting(a -> a.tipo().name()).contains("COTACAO_CANCELADA");
    }

    @Test
    void cotacaoQueVirouPedidoNaoCancela() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13"));
        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, "5"));
        c.fechamento.gerarPedidos(c.restaurante, cotacao);

        falhaCom(Erro.COTACAO_FECHADA, () -> c.rodada.cancelar(c.restaurante, cotacao));
    }

    @Test
    void prorrogarReabreOLinkDeQuemPerdeuOPrazo() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.tomate, "7.7"));
        c.relogio.avancar(Duration.ofDays(3));
        falhaCom(Erro.PRAZO_ENCERRADO, () -> c.fornecedorResponde(cotacao, c.hortifruti, preco(c.tomate, "50")));

        c.rodada.prorrogar(c.restaurante, cotacao, Cenario.PRAZO.plus(Duration.ofDays(4)));

        c.fornecedorResponde(cotacao, c.hortifruti, preco(c.tomate, "50"));
        assertThat(c.painel.montar(c.restaurante, cotacao).fornecedoresQueResponderam()).isEqualTo(1);
        falhaCom(Erro.PRAZO_INVALIDO, () -> c.rodada.prorrogar(c.restaurante, cotacao, Cenario.PRAZO));
        falhaCom(Erro.PRAZO_INVALIDO, () -> c.rodada.prorrogar(c.restaurante, cotacao, null));
    }

    @Test
    void restauranteLancaOsPrecosDeQuemRespondeuPeloWhatsappMesmoDepoisDoPrazo() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.tomate, "7.7"));
        c.relogio.avancar(Duration.ofDays(3));

        CotacaoParaResponder formulario = c.rodada.paraLancar(c.restaurante, cotacao, c.atacado);
        assertThat(formulario.nomeFornecedor()).isEqualTo("Atacado Bom Preço");
        assertThat(formulario.itens()).extracting(CotacaoParaResponder.ItemParaCotar::descricao)
                .containsExactly("Arroz agulhinha", "Tomate");
        c.rodada.lancarPrecos(c.restaurante, cotacao, c.atacado,
                List.of(preco(c.arroz, "5.00"), Cenario.naoTem(c.tomate)));

        Painel painel = c.painel.montar(c.restaurante, cotacao);
        assertThat(painel.fornecedoresQueResponderam()).isEqualTo(1);
        assertThat(c.atividadesEmOrdem(c.restaurante).getLast().detalhe())
                .isEqualTo("Atacado Bom Preço: 1 item com preço, 1 sem estoque");
    }

    @Test
    void lancarPrecoRecusaPrecoZeradoEFornecedorDeForaDaCotacao() {
        CotacaoId cotacao = c.rodadaEnviada(Map.of(c.arroz, "13"));

        falhaCom(Erro.PRECO_INVALIDO, () -> c.rodada.lancarPrecos(c.restaurante, cotacao, c.atacado,
                List.of(preco(c.arroz, "0"))));
        falhaCom(Erro.FORNECEDOR_FORA_DA_COTACAO, () -> c.rodada.lancarPrecos(c.restaurante, cotacao, c.hortifruti,
                List.of(preco(c.tomate, "10"))));
        falhaCom(Erro.FORNECEDOR_FORA_DA_COTACAO, () -> c.rodada.paraLancar(c.restaurante, cotacao, c.hortifruti));
    }

    @Test
    void cotacaoEmAndamentoAteVirarPedido() {
        assertThat(c.rodada.emAndamento(c.restaurante)).isEmpty();

        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagemPadrao(), Cenario.PRAZO).cotacao();

        assertThat(c.rodada.emAndamento(c.restaurante)).contains(cotacao);
    }
}
