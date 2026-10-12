package br.com.kvmsystem.compras.application.cotacao;

import br.com.kvmsystem.compras.application.erro.Erro;
import br.com.kvmsystem.compras.application.teste.Cenario;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static br.com.kvmsystem.compras.application.teste.Cenario.dec;
import static br.com.kvmsystem.compras.application.teste.Verificacoes.falhaCom;
import static br.com.kvmsystem.compras.domain.cotacao.RespostaItem.comPreco;
import static br.com.kvmsystem.compras.domain.cotacao.RespostaItem.indisponivel;
import static org.assertj.core.api.Assertions.assertThat;

/** Tomate: atacado 45,00 × 4 cx (sugerido) e hortifruti 50,00 × 3 cx. */
class PainelDeComparacaoTest {

    private final Cenario c = new Cenario().comCatalogo();
    private CotacaoId cotacao;

    @BeforeEach
    void rodadaRespondida() {
        cotacao = c.rodada.preparar(c.contagemFechada(Map.of(c.tomate, "7.7")), Cenario.PRAZO).cotacao();
        c.rodada.publicar(cotacao);
        c.relay.fornecedorResponde(cotacao, c.atacado, c.relogio.instant(), comPreco(c.tomate, dec("45.00")));
        c.relay.fornecedorResponde(cotacao, c.hortifruti, c.relogio.instant(), comPreco(c.tomate, dec("50.00")));
        c.rodada.sincronizar(cotacao);
    }

    @Test
    void trocaFicaGravadaNaCotacao() {
        c.painel.trocarFornecedor(cotacao, c.tomate, c.hortifruti);

        Painel reaberto = c.painel.montar(cotacao);

        assertThat(reaberto.comparacao().escolha(c.tomate).orElseThrow().fornecedor()).isEqualTo(c.hortifruti);
        assertThat(reaberto.comparacao().escolha(c.tomate).orElseThrow().manual()).isTrue();
        assertThat(reaberto.trocasDescartadas()).isEmpty();
    }

    @Test
    void desfazerVoltaParaASugestao() {
        c.painel.trocarFornecedor(cotacao, c.tomate, c.hortifruti);

        Painel painel = c.painel.desfazerTroca(cotacao, c.tomate);

        assertThat(painel.comparacao().escolha(c.tomate).orElseThrow().fornecedor()).isEqualTo(c.atacado);
        assertThat(c.painel.montar(cotacao).comparacao().resumo().itensTrocados()).isZero();
    }

    @Test
    void naoTrocaParaQuemNaoTemPreco() {
        c.relogio.avancar(Duration.ofMinutes(5));
        c.relay.fornecedorResponde(cotacao, c.hortifruti, c.relogio.instant(), indisponivel(c.tomate));
        c.rodada.sincronizar(cotacao);

        falhaCom(Erro.TROCA_INVALIDA, () -> c.painel.trocarFornecedor(cotacao, c.tomate, c.hortifruti));
    }

    @Test
    void trocaParaQuemFicouSemPrecoEDescartadaEAvisada() {
        c.painel.trocarFornecedor(cotacao, c.tomate, c.hortifruti);

        // o hortifruti responde de novo: acabou o tomate
        c.relogio.avancar(Duration.ofMinutes(5));
        c.relay.fornecedorResponde(cotacao, c.hortifruti, c.relogio.instant(), indisponivel(c.tomate));
        c.rodada.sincronizar(cotacao);

        Painel painel = c.painel.montar(cotacao);
        assertThat(painel.trocasDescartadas()).containsExactly(c.tomate);
        assertThat(painel.comparacao().escolha(c.tomate).orElseThrow().fornecedor()).isEqualTo(c.atacado);
    }

    @Test
    void cotacaoFechadaNaoAceitaTroca() {
        c.fechamento.gerarPedidos(cotacao);

        falhaCom(Erro.COTACAO_FECHADA, () -> c.painel.trocarFornecedor(cotacao, c.tomate, c.hortifruti));
        falhaCom(Erro.COTACAO_FECHADA, () -> c.painel.desfazerTroca(cotacao, c.tomate));
    }
}
