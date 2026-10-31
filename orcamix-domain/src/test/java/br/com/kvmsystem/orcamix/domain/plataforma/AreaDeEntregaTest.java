package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.Cidade;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Quem aparece para quem. Se esta regra erra, o restaurante vê fornecedor que
 * não entrega na cidade dele — e a vitrine passa a atrapalhar em vez de ajudar.
 */
class AreaDeEntregaTest {

    private static final Cidade ITAPETININGA = Cidade.de("Itapetininga", "SP");
    private static final Cidade SOROCABA = Cidade.de("Sorocaba", "SP");
    private static final Cidade TATUI = Cidade.de("Tatuí", "SP");

    @Test
    void aCidadeBaseSempreEAtendida() {
        AreaDeEntrega area = AreaDeEntrega.apenasNaPropriaCidade(ITAPETININGA);

        assertThat(area.atende(ITAPETININGA)).isTrue();
        assertThat(area.atende(SOROCABA)).isFalse();
    }

    @Test
    void oRaioTrazAsCidadesAlcancadas() {
        AreaDeEntrega area = new AreaDeEntrega(ITAPETININGA, 60, Set.of(TATUI, SOROCABA));

        assertThat(area.atende(TATUI)).isTrue();
        assertThat(area.atende(SOROCABA)).isTrue();
        assertThat(area.quantidadeDeCidades()).isEqualTo(3);
    }

    @Test
    void acentoECaixaNaoMudamACidade() {
        AreaDeEntrega area = new AreaDeEntrega(ITAPETININGA, 60, Set.of(TATUI));

        assertThat(area.atende(Cidade.de("TATUI", "sp"))).isTrue();
        assertThat(area.atende(Cidade.de("itapetininga", "SP"))).isTrue();
    }

    @Test
    void cidadeDeOutroEstadoComMesmoNomeNaoEAMesma() {
        AreaDeEntrega area = new AreaDeEntrega(ITAPETININGA, 60, Set.of(Cidade.de("Campinas", "SP")));

        assertThat(area.atende(Cidade.de("Campinas", "RS"))).isFalse();
    }

    @Test
    void tirarCidadeFuncionaMasACidadeBaseNaoSai() {
        AreaDeEntrega area = new AreaDeEntrega(ITAPETININGA, 60, Set.of(TATUI, SOROCABA));

        assertThat(area.sem(SOROCABA).atende(SOROCABA)).isFalse();
        assertThat(area.sem(ITAPETININGA).atende(ITAPETININGA)).isTrue();
    }

    @Test
    void raioNegativoNaoExiste() {
        assertThatThrownBy(() -> new AreaDeEntrega(ITAPETININGA, -1, Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("raio");
    }

    @Test
    void fornecedorDesativadoNaoAtendeNinguem() {
        ContaDeFornecedor conta = ContaDeFornecedor.nova("12345678000190", "Laticínios Serra LTDA",
                "comercial@serra.com.br", "+5515997001122", ITAPETININGA);

        assertThat(conta.atende(ITAPETININGA)).isTrue();
        conta.desativar();
        assertThat(conta.atende(ITAPETININGA)).isFalse();
    }
}
