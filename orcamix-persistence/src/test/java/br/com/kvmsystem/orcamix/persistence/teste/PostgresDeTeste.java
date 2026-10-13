package br.com.kvmsystem.orcamix.persistence.teste;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.flywaydb.core.Flyway;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Um PostgreSQL de verdade, subido uma vez para todos os testes do módulo, com
 * as migrations do Flyway aplicadas. Cada teste começa de um banco vazio
 * ({@link #limpar()}).
 */
public final class PostgresDeTeste {

    private static EmbeddedPostgres postgres;
    private static HikariDataSource dataSource;

    private PostgresDeTeste() {
    }

    public static synchronized DataSource dataSource() {
        if (dataSource == null) {
            try {
                postgres = EmbeddedPostgres.builder().start();
            } catch (IOException e) {
                throw new UncheckedIOException("não foi possível subir o PostgreSQL de teste", e);
            }
            HikariConfig configuracao = new HikariConfig();
            configuracao.setJdbcUrl(postgres.getJdbcUrl("postgres", "postgres"));
            configuracao.setMaximumPoolSize(8);
            HikariDataSource fonte = new HikariDataSource(configuracao);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    fonte.close();
                    postgres.close();
                } catch (IOException | RuntimeException ignorado) {
                    // a JVM está saindo
                }
            }));
            Flyway.configure()
                    .dataSource(fonte)
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();
            dataSource = fonte;
        }
        return dataSource;
    }

    /** Apaga todos os dados e reinicia a numeração de ordem. O schema continua. */
    public static void limpar() {
        try (Connection conexao = dataSource().getConnection(); Statement comando = conexao.createStatement()) {
            comando.execute("truncate table estabelecimento restart identity cascade");
        } catch (SQLException e) {
            throw new IllegalStateException("não foi possível limpar o banco de teste", e);
        }
    }
}
