package br.com.kvmsystem.orcamix.domain.contagem;

import java.util.Objects;
import java.util.UUID;

/** Identidade de uma {@link ListaDeContagem}. */
public record ListaDeContagemId(UUID valor) {

    public ListaDeContagemId {
        Objects.requireNonNull(valor, "valor do ListaDeContagemId é obrigatório");
    }

    public static ListaDeContagemId novo() {
        return new ListaDeContagemId(UUID.randomUUID());
    }

    public static ListaDeContagemId de(String valor) {
        return new ListaDeContagemId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
