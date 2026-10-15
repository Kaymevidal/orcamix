package br.com.kvmsystem.orcamix.domain;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Checagens de invariantes usadas pelas entidades do domínio.
 * Violação aqui é erro de programação ou dado corrompido, não erro do usuário:
 * a validação de formulário acontece antes, na camada de interface.
 */
public final class Validacoes {

    private Validacoes() {
    }

    public static String exigirTexto(String valor, String campo) {
        Objects.requireNonNull(valor, campo + " é obrigatório");
        String limpo = valor.strip();
        if (limpo.isEmpty()) {
            throw new IllegalArgumentException(campo + " não pode ser vazio");
        }
        return limpo;
    }

    public static BigDecimal exigirNaoNegativo(BigDecimal valor, String campo) {
        Objects.requireNonNull(valor, campo + " é obrigatório");
        if (valor.signum() < 0) {
            throw new IllegalArgumentException(campo + " não pode ser negativo: " + valor);
        }
        return valor;
    }

    public static BigDecimal exigirPositivo(BigDecimal valor, String campo) {
        Objects.requireNonNull(valor, campo + " é obrigatório");
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException(campo + " deve ser maior que zero: " + valor);
        }
        return valor;
    }

    /**
     * E.164: "+", código do país e número, só dígitos. Ex.: +5515999998888. É o que o link wa.me aceita.
     * A mensagem não repete o telefone nem o e-mail (abaixo): ela vai para o log, e dado pessoal não.
     */
    public static String exigirTelefoneE164(String telefone, String campo) {
        String valor = exigirTexto(telefone, campo);
        if (!E164.matcher(valor).matches()) {
            throw new IllegalArgumentException(
                    campo + " deve estar no formato E.164 (ex.: +5515999998888), veio com "
                            + valor.length() + " caracteres");
        }
        return valor;
    }

    private static final Pattern E164 = Pattern.compile("\\+[1-9]\\d{7,14}");

    /**
     * E-mail sem espaços nas pontas e em minúsculas — é assim que ele é
     * guardado e comparado no login. A checagem de formato é só a básica:
     * quem confirma que o e-mail existe é o envio de confirmação.
     */
    public static String exigirEmail(String email, String campo) {
        String valor = exigirTexto(email, campo).toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(valor).matches()) {
            throw new IllegalArgumentException(campo + " não é um e-mail válido");
        }
        return valor;
    }

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    /** Texto opcional: devolve {@code null} para nulo ou em branco, senão o texto sem espaços nas pontas. */
    public static String textoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.strip();
    }
}
