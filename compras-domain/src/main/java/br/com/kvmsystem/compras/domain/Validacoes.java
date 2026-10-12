package br.com.kvmsystem.compras.domain;

import java.math.BigDecimal;
import java.util.Objects;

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

    /** Texto opcional: devolve {@code null} para nulo ou em branco, senão o texto sem espaços nas pontas. */
    public static String textoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.strip();
    }
}
