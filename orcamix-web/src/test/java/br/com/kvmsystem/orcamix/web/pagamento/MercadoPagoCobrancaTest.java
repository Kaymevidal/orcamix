package br.com.kvmsystem.orcamix.web.pagamento;

import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class MercadoPagoCobrancaTest {

    @ParameterizedTest
    @CsvSource({
            "authorized, AUTORIZADA",
            "pending, PENDENTE",
            "paused, PAUSADA",
            "cancelled, CANCELADA",
            "unknown, PENDENTE"
    })
    void mapeiaStatusDoMercadoPago(String entrada, StatusDaAssinatura esperado) {
        assertThat(MercadoPagoCobranca.mapearStatus(entrada)).isEqualTo(esperado);
    }
}
