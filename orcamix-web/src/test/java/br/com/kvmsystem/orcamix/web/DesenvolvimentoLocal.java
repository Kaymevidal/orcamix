package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.conta.AdministracaoDeContas;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.time.ZoneId;

/**
 * Sobe o OrçaFood na máquina de desenvolvimento, sem instalar nada: um PostgreSQL
 * embutido com os dados em {@code .dev-data/} (sobrevivem entre execuções), captcha
 * desligado, cookie sem HTTPS e uma conta de dev. Fica nos testes, fora do jar.
 *
 * <p>Entrar em http://localhost:8080 com {@code dev@orcamix.local} / {@code senha-de-dev-123}.
 * Para recomeçar do zero, apague a pasta {@code .dev-data/}.
 */
public final class DesenvolvimentoLocal {

    private static final String EMAIL = "dev@orcamix.local";
    private static final String SENHA = "senha-de-dev-123";

    private DesenvolvimentoLocal() {
    }

    public static void main(String[] args) throws Exception {
        Path dados = Path.of(".dev-data").toAbsolutePath();
        EmbeddedPostgres postgres = EmbeddedPostgres.builder()
                .setDataDirectory(dados.resolve("postgres"))
                .setCleanDataDirectory(false)
                .setPort(54329)
                .start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                postgres.close();
            } catch (Exception ignorado) {
                // a JVM está saindo
            }
        }));

        System.setProperty("spring.datasource.url", "jdbc:postgresql://localhost:" + postgres.getPort() + "/postgres");
        System.setProperty("spring.datasource.username", "postgres");
        System.setProperty("spring.datasource.password", "");
        System.setProperty("ORCAMIX_CAPTCHA", "desligado");
        System.setProperty("ORCAMIX_COOKIE_SEGURO", "false");
        System.setProperty("spring.thymeleaf.cache", "false");
        // empresa de mentira: com ela o cadastro público (/assinar) abre e as páginas mostram o rodapé completo
        System.setProperty("ORCAMIX_EMPRESA_RAZAO_SOCIAL", "Empresa de Desenvolvimento Ltda");
        System.setProperty("ORCAMIX_EMPRESA_CNPJ", "00.000.000/0001-00");
        System.setProperty("ORCAMIX_EMPRESA_ENDERECO", "Rua de Desenvolvimento, 1, São Paulo/SP");

        ConfigurableApplicationContext contexto = SpringApplication.run(OrcaMixApplication.class, args);
        try {
            contexto.getBean(AdministracaoDeContas.class).criarConta("Restaurante de Dev",
                    ZoneId.of("America/Sao_Paulo"), "Dev", EMAIL, SENHA);
            System.out.println("Conta de dev criada: " + EMAIL + " / " + SENHA);
        } catch (ErroDeAplicacao jaExiste) {
            System.out.println("Conta de dev: " + EMAIL + " / " + SENHA);
        }
    }
}
