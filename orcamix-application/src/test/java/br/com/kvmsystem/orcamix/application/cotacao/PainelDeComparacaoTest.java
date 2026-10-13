package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.naoTem;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

/** Tomate: atacado 45,00 × 4 cx (sugerido) e hortifruti 50,00 × 3 cx. */
class PainelDeComparacaoTest {

    private final Cenario c = new Cenario().comCatalogo();
    private CotacaoId cotacao;

    @BeforeEach
    void rodadaRespondida() {
        cotacao = c.rodadaEnviada(Map.of(c.tomate, "7.7"));
        c.fornecedorResponde(cotacao, c.atacado, preco(c.tomate, "45.00"));
        c.fornecedorResponde(cotacao, c.hortifruti, preco(c.tomate, "50.00"));
    }

    @Test
    void trocaFicaGravadaNaCotacao() {
        c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti);

        Painel reaberto = c.painel.montar(c.restaurante, cotacao);

        assertThat(reaberto.comparacao().escolha(c.tomate).orElseThrow().fornecedor()).isEqualTo(c.hortifruti);
        assertThat(reaberto.comparacao().escolha(c.tomate).orElseThrow().manual()).isTrue();
        assertThat(reaberto.trocasDescartadas()).isEmpty();
    }

    @Test
    void desfazerVoltaParaASugestao() {
        c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti);

        Painel painel = c.painel.desfazerTroca(c.restaurante, cotacao, c.tomate);

        assertThat(painel.comparacao().escolha(c.tomate).orElseThrow().fornecedor()).isEqualTo(c.atacado);
        assertThat(c.painel.montar(c.restaurante, cotacao).comparacao().resumo().itensTrocados()).isZero();
    }

    @Test
    void naoTrocaParaQuemNaoTemPreco() {
        c.relogio.avancar(Duration.ofMinutes(5));
        c.fornecedorResponde(cotacao, c.hortifruti, naoTem(c.tomate));

        falhaCom(Erro.TROCA_INVALIDA, () -> c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti));
    }

    @Test
    void trocaParaQuemFicouSemPrecoEDescartadaEAvisada() {
        c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti);

        // o hortifruti responde de novo: acabou o tomate
        c.relogio.avancar(Duration.ofMinutes(5));
        c.fornecedorResponde(cotacao, c.hortifruti, naoTem(c.tomate));

        Painel painel = c.painel.montar(c.restaurante, cotacao);
        assertThat(painel.trocasDescartadas()).containsExactly(c.tomate);
        assertThat(painel.comparacao().escolha(c.tomate).orElseThrow().fornecedor()).isEqualTo(c.atacado);
    }

    @Test
    void cotacaoFechadaNaoAceitaTroca() {
        c.fechamento.gerarPedidos(c.restaurante, cotacao);

        falhaCom(Erro.COTACAO_FECHADA, () -> c.painel.trocarFornecedor(c.restaurante, cotacao, c.tomate, c.hortifruti));
        falhaCom(Erro.COTACAO_FECHADA, () -> c.painel.desfazerTroca(c.restaurante, cotacao, c.tomate));
    }
}
