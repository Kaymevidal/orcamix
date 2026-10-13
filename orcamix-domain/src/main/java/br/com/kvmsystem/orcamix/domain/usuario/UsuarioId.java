package br.com.kvmsystem.orcamix.domain.usuario;

import java.util.Objects;
import java.util.UUID;

/** Identidade de um {@link Usuario}. */
public record UsuarioId(UUID valor) {

    public UsuarioId {
        Objects.requireNonNull(valor, "valor do UsuarioId é obrigatório");
    }

    public static UsuarioId novo() {
        return new UsuarioId(UUID.randomUUID());
    }

    public static UsuarioId de(String valor) {
        return new UsuarioId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
