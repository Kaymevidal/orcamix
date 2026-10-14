package br.com.kvmsystem.orcamix.web.admin;

import br.com.kvmsystem.orcamix.application.conta.AdministracaoDeContas;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.web.seguranca.CodificadorBcrypt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Os comandos de administração do MVP — a conta do João é criada por nós, não
 * por cadastro público:
 *
 * <pre>
 * ORCAMIX_ADMIN_SENHA=... java -jar orcamix-web.jar --orcamix.admin.comando=criar-conta \
 *     --orcamix.admin.restaurante="Restaurante do João" --orcamix.admin.nome="João" \
 *     --orcamix.admin.email=joao@restaurante.com.br
 *
 * ORCAMIX_ADMIN_SENHA=... java -jar orcamix-web.jar --orcamix.admin.comando=redefinir-senha \
 *     --orcamix.admin.email=joao@restaurante.com.br
 * </pre>
 *
 * <p>A senha vem de variável de ambiente, nunca de argumento: argumento de linha
 * de comando aparece na lista de processos da máquina. Roda e sai, sem abrir
 * o servidor.
 */
@Component
@ConditionalOnProperty("orcamix.admin.comando")
class ComandoDeAdministracao implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ComandoDeAdministracao.class);
    private static final String FUSO_PADRAO = "America/Sao_Paulo";

    private final AdministracaoDeContas contas;
    private final Environment ambiente;

    ComandoDeAdministracao(AdministracaoDeContas contas, Environment ambiente) {
        this.contas = contas;
        this.ambiente = ambiente;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        String comando = ambiente.getRequiredProperty("orcamix.admin.comando");
        String senha = ambiente.getProperty("ORCAMIX_ADMIN_SENHA", "");
        if (!CodificadorBcrypt.cabeNoBcrypt(senha)) {
            throw new IllegalStateException("A senha passa de " + CodificadorBcrypt.TAMANHO_MAXIMO_EM_BYTES
                    + " bytes. Escolha uma menor.");
        }
        try {
            switch (comando) {
                case "criar-conta" -> {
                    contas.criarConta(
                            obrigatorio("orcamix.admin.restaurante"),
                            fuso(),
                            obrigatorio("orcamix.admin.nome"),
                            obrigatorio("orcamix.admin.email"),
                            senha);
                    LOG.info("Conta criada para {} ({}).", ambiente.getProperty("orcamix.admin.restaurante"),
                            ambiente.getProperty("orcamix.admin.email"));
                }
                case "redefinir-senha" -> {
                    contas.redefinirSenha(obrigatorio("orcamix.admin.email"), senha);
                    LOG.info("Senha redefinida para {}.", ambiente.getProperty("orcamix.admin.email"));
                }
                default -> throw new IllegalArgumentException(
                        "Comando desconhecido: " + comando + ". Use criar-conta ou redefinir-senha.");
            }
        } catch (ErroDeAplicacao erro) {
            // a mensagem do catálogo, sem stacktrace, e saída com erro
            throw new IllegalStateException(erro.codigo() + " " + erro.mensagem() + " " + erro.comoResolver(), null);
        }
    }

    private String obrigatorio(String propriedade) {
        String valor = ambiente.getProperty(propriedade, "");
        if (valor.isBlank()) {
            throw new IllegalArgumentException("Falta o argumento --" + propriedade + "=...");
        }
        return valor;
    }

    private ZoneId fuso() {
        String texto = ambiente.getProperty("orcamix.admin.fuso", FUSO_PADRAO);
        try {
            return ZoneId.of(texto);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Fuso horário inválido: " + texto
                    + ". Exemplo: America/Sao_Paulo.", e);
        }
    }
}
