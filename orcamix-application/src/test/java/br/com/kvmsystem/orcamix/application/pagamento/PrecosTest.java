package br.com.kvmsystem.orcamix.application.pagamento;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PrecosTest {

    @Test
    void mensalEFixo() {
        assertThat(Precos.valorDo(Plano.MENSAL)).isEqualByComparingTo("149.00");
    }

    @Test
    void anualSaoDezMesesEEquivalenteMensalDividePorDoze() {
        assertThat(Precos.anual()).isEqualByComparingTo("1490.00");
        assertThat(Precos.valorDo(Plano.ANUAL)).isEqualByComparingTo("1490.00");
        assertThat(Precos.mensalEquivalenteDoAnual()).isEqualByComparingTo("124.17");
    }
}
