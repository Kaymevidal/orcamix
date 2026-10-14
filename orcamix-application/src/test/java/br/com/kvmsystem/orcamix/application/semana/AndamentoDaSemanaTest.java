package br.com.kvmsystem.orcamix.application.semana;

import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana.Etapa;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import org.junit.jupiter.api.Test;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static org.assertj.core.api.Assertions.assertThat;

class AndamentoDaSemanaTest {

    private final Cenario c = new Cenario().comCatalogo();

    @Test
    void restauranteQueNuncaContouComecaSemRodada() {
        assertThat(c.andamento.situacao(c.restaurante).etapa()).isEqualTo(Etapa.SEM_RODADA);
        assertThat(c.andamento.situacao(c.restaurante).contagemOpcional()).isEmpty();
    }

    @Test
    void acompanhaAsEtapasDaSemanaAteOsPedidos() {
        ContagemId contagem = c.contagem.abrir(c.restaurante, "João");
        assertThat(c.andamento.situacao(c.restaurante)).satisfies(situacao -> {
            assertThat(situacao.etapa()).isEqualTo(Etapa.CONTANDO);
            assertThat(situacao.contagem()).isEqualTo(contagem);
        });

        c.contagem.registrar(c.restaurante, contagem, c.arroz, dec("13"));
        c.contagem.fechar(c.restaurante, contagem);
        assertThat(c.andamento.situacao(c.restaurante).etapa()).isEqualTo(Etapa.PRONTA_PARA_COTAR);
        assertThat(c.andamento.situacao(c.restaurante).contagem()).isEqualTo(contagem);

        CotacaoId cotacao = c.rodada.preparar(c.restaurante, contagem, Cenario.PRAZO).cotacao();
        assertThat(c.andamento.situacao(c.restaurante)).satisfies(situacao -> {
            assertThat(situacao.etapa()).isEqualTo(Etapa.COTANDO);
            assertThat(situacao.cotacao()).isEqualTo(cotacao);
        });

        c.rodada.enviar(c.restaurante, cotacao);
        c.fornecedorResponde(cotacao, c.atacado, preco(c.arroz, "5.00"));
        assertThat(c.andamento.situacao(c.restaurante).etapa()).isEqualTo(Etapa.COTANDO);

        c.fechamento.gerarPedidos(c.restaurante, cotacao);
        assertThat(c.andamento.situacao(c.restaurante)).satisfies(situacao -> {
            assertThat(situacao.etapa()).isEqualTo(Etapa.PEDIDOS);
            assertThat(situacao.cotacao()).isEqualTo(cotacao);
        });

        ContagemId proxima = c.contagem.abrir(c.restaurante, "João");
        assertThat(c.andamento.situacao(c.restaurante)).satisfies(situacao -> {
            assertThat(situacao.etapa()).isEqualTo(Etapa.CONTANDO);
            assertThat(situacao.contagem()).isEqualTo(proxima);
        });
    }

    @Test
    void cadaRestauranteTemAEtapaDele() {
        c.contagem.abrir(c.restaurante, "João");

        assertThat(c.andamento.situacao(c.outroRestaurante()).etapa()).isEqualTo(Etapa.SEM_RODADA);
    }
}
