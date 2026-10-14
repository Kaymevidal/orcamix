package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.conta.Autenticacao;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * O comando que cria a conta do João no servidor: a aplicação montada como no
 * {@code main}, sem servidor web, configurada pelas mesmas variáveis de ambiente
 * da produção (captcha ligado) e com PostgreSQL de verdade.
 */
class ComandoDeAdministracaoTest {

    @Test
    void criaAContaSemSubirOServidorEOLoginPassaAFuncionar() {
        String email = emailNovo();

        try (ConfigurableApplicationContext contexto = rodar("senha-do-joao-123", "criar-conta",
                "--orcamix.admin.restaurante=Restaurante do João", "--orcamix.admin.nome=João",
                "--orcamix.admin.email=" + email)) {
            assertThat(contexto.containsBean("cadeiaDeSeguranca")).isFalse();
            assertThat(contexto.getBean(Autenticacao.class).entrar(email, "senha-do-joao-123")).isPresent();
        }
    }

    @Test
    void redefinirASenhaTrocaASenhaQueEntra() {
        String email = emailNovo();
        rodar("senha-antiga-123", "criar-conta", "--orcamix.admin.restaurante=Bistrô",
                "--orcamix.admin.nome=Ana", "--orcamix.admin.email=" + email).close();

        try (ConfigurableApplicationContext contexto = rodar("senha-nova-456", "redefinir-senha",
                "--orcamix.admin.email=" + email)) {
            Autenticacao autenticacao = contexto.getBean(Autenticacao.class);
            assertThat(autenticacao.entrar(email, "senha-antiga-123")).isEmpty();
            assertThat(autenticacao.entrar(email, "senha-nova-456")).isPresent();
        }
    }

    @Test
    void comandoDesconhecidoFalhaDizendoOsQueExistem() {
        assertThatThrownBy(() -> rodar("senha-qualquer-123", "apagar-tudo").close())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Comando desconhecido: apagar-tudo")
                .hasMessageContaining("criar-conta ou redefinir-senha");
    }

    private static ConfigurableApplicationContext rodar(String senha, String comando, String... argumentos) {
        String[] args = new String[argumentos.length + 1];
        args[0] = "--orcamix.admin.comando=" + comando;
        System.arraycopy(argumentos, 0, args, 1, argumentos.length);
        return OrcaMixApplication.aplicacao(args)
                .properties(Map.of(
                        "SPRING_DATASOURCE_URL", BancoDeTeste.url(),
                        "SPRING_DATASOURCE_USERNAME", "postgres",
                        "ORCAMIX_TURNSTILE_SITE_KEY", "chave-de-teste",
                        "ORCAMIX_TURNSTILE_SECRET", "segredo-de-teste",
                        "ORCAMIX_ADMIN_SENHA", senha))
                .run(args);
    }

    private static String emailNovo() {
        return "conta." + UUID.randomUUID() + "@teste.com.br";
    }
}
