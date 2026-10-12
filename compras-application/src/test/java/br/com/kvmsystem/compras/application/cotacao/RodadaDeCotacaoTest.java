package br.com.kvmsystem.compras.application.cotacao;

import br.com.kvmsystem.compras.application.erro.Erro;
import br.com.kvmsystem.compras.application.teste.Cenario;
import br.com.kvmsystem.compras.domain.contagem.ContagemId;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.cotacao.StatusCotacao;
import org.junit.jupiter.api.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.compras.application.teste.Cenario.dec;
import static br.com.kvmsystem.compras.application.teste.Verificacoes.falhaCom;
import static br.com.kvmsystem.compras.domain.cotacao.RespostaItem.comPreco;
import static br.com.kvmsystem.compras.domain.cotacao.RespostaItem.indisponivel;
import static org.assertj.core.api.Assertions.assertThat;

class RodadaDeCotacaoTest {

    private final Cenario c = new Cenario().comCatalogo();

    private ContagemId contagemPadrao() {
        return c.contagemFechada(Map.of(c.arroz, "13", c.feijao, "4", c.tomate, "7.7"));
    }

    private CotacaoId rodadaEnviada() {
        CotacaoId cotacao = c.rodada.preparar(contagemPadrao(), Cenario.PRAZO).cotacao();
        c.rodada.publicar(cotacao);
        return cotacao;
    }

    @Test
    void naoPreparaComContagemAberta() {
        ContagemId aberta = c.contagem.abrir("João");
        c.contagem.registrar(aberta, c.arroz, dec("1"));

        falhaCom(Erro.CONTAGEM_AINDA_ABERTA, () -> c.rodada.preparar(aberta, Cenario.PRAZO));
    }

    @Test
    void soUmaCotacaoEmAndamentoPorVez() {
        c.rodada.preparar(contagemPadrao(), Cenario.PRAZO);
        ContagemId outra = c.contagemFechada(Map.of(c.arroz, "0"));

        falhaCom(Erro.COTACAO_EM_ANDAMENTO, () -> c.rodada.preparar(outra, Cenario.PRAZO));
    }

    @Test
    void estoqueCheioNaoTemNadaACotar() {
        ContagemId contagem = c.contagemFechada(Map.of(c.arroz, "30", c.feijao, "10"));

        falhaCom(Erro.NADA_A_COTAR, () -> c.rodada.preparar(contagem, Cenario.PRAZO));
    }

    @Test
    void soItensSemFornecedorNaoViramCotacao() {
        ContagemId contagem = c.contagemFechada(Map.of(c.sal, "0"));

        falhaCom(Erro.ITENS_SEM_FORNECEDOR, () -> c.rodada.preparar(contagem, Cenario.PRAZO));
    }

    @Test
    void prazoPrecisaSerNoFuturo() {
        ContagemId contagem = contagemPadrao();

        falhaCom(Erro.PRAZO_INVALIDO, () -> c.rodada.preparar(contagem, Cenario.DOMINGO.minusSeconds(1)));
        falhaCom(Erro.PRAZO_INVALIDO, () -> c.rodada.preparar(contagem, null));
    }

    @Test
    void fornecedorDesativadoFicaForaDaRodada() {
        c.cadastroDeFornecedores.desativar(c.hortifruti);

        RodadaPreparada rodada = c.rodada.preparar(contagemPadrao(), Cenario.PRAZO);

        assertThat(rodada.quantidadeFornecedores()).isEqualTo(1);
    }

    @Test
    void relayForaDoArNaoPerdeARodada() {
        CotacaoId cotacao = c.rodada.preparar(contagemPadrao(), Cenario.PRAZO).cotacao();
        c.relay.foraDoAr = true;

        falhaCom(Erro.RELAY_INDISPONIVEL, () -> c.rodada.publicar(cotacao));
        assertThat(c.banco.cotacoes.findById(cotacao).orElseThrow().status()).isEqualTo(StatusCotacao.RASCUNHO);

        c.relay.foraDoAr = false;
        assertThat(c.rodada.publicar(cotacao)).hasSize(2);
        assertThat(c.banco.cotacoes.findById(cotacao).orElseThrow().status()).isEqualTo(StatusCotacao.ENVIADA);
    }

    @Test
    void naoPublicaDuasVezes() {
        CotacaoId cotacao = rodadaEnviada();

        falhaCom(Erro.COTACAO_JA_ENVIADA, () -> c.rodada.publicar(cotacao));
        assertThat(c.relay.publicadas).hasSize(1);
    }

    @Test
    void reenviarLinksSoDepoisDePublicar() {
        CotacaoId cotacao = c.rodada.preparar(contagemPadrao(), Cenario.PRAZO).cotacao();
        falhaCom(Erro.COTACAO_NAO_ENVIADA, () -> c.rodada.convites(cotacao));

        c.rodada.publicar(cotacao);
        List<ConviteDeCotacao> convites = c.rodada.convites(cotacao);

        assertThat(convites).extracting(ConviteDeCotacao::linkCotacao)
                .extracting(Object::toString)
                .containsExactly("https://relay.teste/c/tok1", "https://relay.teste/c/tok2");
    }

    @Test
    void mensagemDoConviteTemLinkEPrazo() {
        CotacaoId cotacao = rodadaEnviada();

        ConviteDeCotacao doAtacado = c.rodada.convites(cotacao).getFirst();
        String texto = URLDecoder.decode(doAtacado.linkWhatsapp().getRawQuery().substring("text=".length()),
                StandardCharsets.UTF_8);

        assertThat(texto).isEqualTo("""
                Olá, Atacado Bom Preço! Aqui é do Restaurante do João.
                Segue o link da nossa cotação desta semana (3 itens):
                https://relay.teste/c/tok1
                É só abrir, preencher os preços e enviar. Prazo: 13/10 às 18:00.""");
    }

    @Test
    void sincronizarComRelayForaDoArNaoQuebra() {
        CotacaoId cotacao = rodadaEnviada();
        c.relay.foraDoAr = true;

        ResultadoSincronizacao resultado = c.rodada.sincronizar(cotacao);

        assertThat(resultado.relayDisponivel()).isFalse();
        assertThat(resultado.respostasNovas()).isZero();
        assertThat(resultado.totalFornecedores()).isEqualTo(2);
    }

    @Test
    void mesmaRespostaNaoContaDuasVezesERespostaNovaSubstitui() {
        CotacaoId cotacao = rodadaEnviada();
        c.relay.fornecedorResponde(cotacao, c.hortifruti, c.relogio.instant(), indisponivel(c.tomate));

        assertThat(c.rodada.sincronizar(cotacao).respostasNovas()).isEqualTo(1);
        assertThat(c.rodada.sincronizar(cotacao).respostasNovas()).isZero();

        c.relogio.avancar(Duration.ofHours(1));
        c.relay.fornecedorResponde(cotacao, c.hortifruti, c.relogio.instant(), comPreco(c.tomate, dec("48")));
        ResultadoSincronizacao resultado = c.rodada.sincronizar(cotacao);

        assertThat(resultado.respostasNovas()).isEqualTo(1);
        assertThat(resultado.fornecedoresQueResponderam()).isEqualTo(1);
        assertThat(c.painel.montar(cotacao).comparacao().escolha(c.tomate).orElseThrow().fornecedor())
                .isEqualTo(c.hortifruti);
    }

    @Test
    void rascunhoNaoBuscaRespostas() {
        CotacaoId cotacao = c.rodada.preparar(contagemPadrao(), Cenario.PRAZO).cotacao();
        c.relay.foraDoAr = true;

        ResultadoSincronizacao resultado = c.rodada.sincronizar(cotacao);

        assertThat(resultado.relayDisponivel()).isTrue();
        assertThat(resultado.fornecedoresQueResponderam()).isZero();
    }

    @Test
    void cotacaoEmAndamentoTravaAtualizacao() {
        assertThat(c.rodada.emAndamento()).isEmpty();

        CotacaoId cotacao = c.rodada.preparar(contagemPadrao(), Cenario.PRAZO).cotacao();

        assertThat(c.rodada.emAndamento()).contains(cotacao);
    }
}
