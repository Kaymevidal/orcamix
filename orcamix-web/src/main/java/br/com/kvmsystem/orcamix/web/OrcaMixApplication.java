package br.com.kvmsystem.orcamix.web;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Arrays;

/**
 * Sobe o OrçaFood. Com {@code --orcamix.admin.comando=...} roda um comando de
 * administração (criar conta, redefinir senha) e sai, sem abrir o servidor web.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class OrcaMixApplication {

    private static final String PREFIXO_DO_COMANDO = "--orcamix.admin.comando=";

    public static void main(String[] args) {
        ConfigurableApplicationContext contexto = aplicacao(args).run(args);
        if (comandoDeAdministracao(args)) {
            System.exit(SpringApplication.exit(contexto));
        }
    }

    static SpringApplicationBuilder aplicacao(String[] args) {
        SpringApplicationBuilder aplicacao = new SpringApplicationBuilder(OrcaMixApplication.class);
        if (comandoDeAdministracao(args)) {
            aplicacao.web(WebApplicationType.NONE).bannerMode(Banner.Mode.OFF);
        }
        return aplicacao;
    }

    private static boolean comandoDeAdministracao(String[] args) {
        return Arrays.stream(args).anyMatch(arg -> arg.startsWith(PREFIXO_DO_COMANDO));
    }
}
