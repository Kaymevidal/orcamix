package br.com.kvmsystem.orcamix.application.port;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GeradorDeTokenTest {

    @Test
    void tokenSeguroTem128BitsEmTextoQueCabeNaUrl() {
        GeradorDeToken gerador = GeradorDeToken.seguro();
        Set<String> gerados = new HashSet<>();

        for (int i = 0; i < 10_000; i++) {
            String token = gerador.novo();
            assertThat(token).hasSize(22).matches("[A-Za-z0-9_-]+");
            gerados.add(token);
        }

        assertThat(gerados).hasSize(10_000);
    }
}
