package br.com.kvmsystem.orcamix.domain.contagem;

import java.util.Objects;
import java.util.UUID;

/** Identidade de uma {@link Contagem}. */
public record ContagemId(UUID valor) {

    public ContagemId {
        Objects.requireNonNull(valor, "valor do ContagemId é obrigatório");
    }

    public static ContagemId novo() {
        return new ContagemId(UUID.randomUUID());
    }

    public static ContagemId de(String valor) {
        return new ContagemId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
