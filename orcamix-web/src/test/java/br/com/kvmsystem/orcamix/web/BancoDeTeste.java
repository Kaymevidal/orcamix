package br.com.kvmsystem.orcamix.web;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Um PostgreSQL de verdade, subido uma vez para os testes de integração da web. */
final class BancoDeTeste {

    private static EmbeddedPostgres postgres;

    private BancoDeTeste() {
    }

    static synchronized String url() {
        if (postgres == null) {
            try {
                postgres = EmbeddedPostgres.builder().start();
            } catch (IOException e) {
                throw new UncheckedIOException("não foi possível subir o PostgreSQL de teste", e);
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    postgres.close();
                } catch (IOException | RuntimeException ignorado) {
                    // a JVM está saindo
                }
            }));
        }
        return "jdbc:postgresql://localhost:" + postgres.getPort() + "/postgres";
    }
}
