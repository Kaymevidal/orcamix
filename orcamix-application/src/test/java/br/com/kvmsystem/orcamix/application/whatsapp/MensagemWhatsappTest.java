package br.com.kvmsystem.orcamix.application.whatsapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

class MensagemWhatsappTest {

    @Test
    void linkLevaONumeroSemMaisEOTextoCodificado() {
        URI link = MensagemWhatsapp.link("+5515999998888", "Olá, João!\nPedido: 10 kg & 3 cx");

        assertThat(link).hasToString(
                "https://wa.me/5515999998888?text=Ol%C3%A1%2C%20Jo%C3%A3o%21%0APedido%3A%2010%20kg%20%26%203%20cx");
    }

    @ParameterizedTest(name = "{0} → \"{1}\"")
    @CsvSource({
            "10, 10",
            "10.000, 10",
            "2.5, '2,5'",
            "0.250, '0,25'",
            "100, 100",
    })
    void quantidadeSemZerosSobrandoEComVirgula(BigDecimal valor, String esperado) {
        assertThat(MensagemWhatsapp.quantidade(valor)).isEqualTo(esperado);
    }
}
