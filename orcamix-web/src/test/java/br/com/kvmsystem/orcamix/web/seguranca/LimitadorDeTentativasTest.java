package br.com.kvmsystem.orcamix.web.seguranca;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LimitadorDeTentativasTest {

    /** Relógio que só anda quando o teste manda. */
    private static final class Relogio extends Clock {
        private Instant agora = Instant.parse("2026-10-13T12:00:00Z");

        void avancar(Duration duracao) {
            agora = agora.plus(duracao);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    private final Relogio relogio = new Relogio();
    private final LimitadorDeTentativas limitador =
            new LimitadorDeTentativas(relogio, Duration.ofMinutes(15), 100);

    @Test
    void contaAsOcorrenciasDaChaveNaJanela() {
        limitador.registrar("email:joao@x.com");
        limitador.registrar("email:joao@x.com");
        limitador.registrar("email:ana@x.com");

        assertThat(limitador.contar("email:joao@x.com")).isEqualTo(2);
        assertThat(limitador.contar("email:ana@x.com")).isEqualTo(1);
        assertThat(limitador.contar("email:ninguem@x.com")).isZero();
    }

    @Test
    void atingiuQuandoChegaAoMaximo() {
        for (int i = 0; i < 4; i++) {
            limitador.registrar("chave");
        }
        assertThat(limitador.atingiu("chave", 5)).isFalse();

        limitador.registrar("chave");

        assertThat(limitador.atingiu("chave", 5)).isTrue();
    }

    @Test
    void ocorrenciaForaDaJanelaNaoConta() {
        limitador.registrar("chave");
        relogio.avancar(Duration.ofMinutes(10));
        limitador.registrar("chave");
        assertThat(limitador.contar("chave")).isEqualTo(2);

        relogio.avancar(Duration.ofMinutes(6));

        assertThat(limitador.contar("chave")).isEqualTo(1);
    }

    @Test
    void desbloqueiaDepoisDaJanela() {
        for (int i = 0; i < 5; i++) {
            limitador.registrar("chave");
        }
        assertThat(limitador.atingiu("chave", 5)).isTrue();

        relogio.avancar(Duration.ofMinutes(16));

        assertThat(limitador.atingiu("chave", 5)).isFalse();
    }

    @Test
    void limparEsqueceAChave() {
        limitador.registrar("chave");
        limitador.registrar("chave");

        limitador.limpar("chave");

        assertThat(limitador.contar("chave")).isZero();
    }

    @Test
    void naoCresceSemLimiteComMuitasChavesDiferentes() {
        LimitadorDeTentativas pequeno = new LimitadorDeTentativas(relogio, Duration.ofMinutes(15), 10);

        for (int i = 0; i < 500; i++) {
            pequeno.registrar("origem-" + i);
            relogio.avancar(Duration.ofMillis(1));
        }

        long guardadas = java.util.stream.IntStream.range(0, 500)
                .filter(i -> pequeno.contar("origem-" + i) > 0)
                .count();
        assertThat(guardadas).isLessThanOrEqualTo(11);
        // as mais recentes são as que ficam
        assertThat(pequeno.contar("origem-499")).isEqualTo(1);
    }
}
