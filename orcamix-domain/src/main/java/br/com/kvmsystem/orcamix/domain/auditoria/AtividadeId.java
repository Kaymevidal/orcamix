package br.com.kvmsystem.orcamix.domain.auditoria;

import java.util.Objects;
import java.util.UUID;

/** Identidade de uma {@link Atividade}. */
public record AtividadeId(UUID valor) {

    public AtividadeId {
        Objects.requireNonNull(valor, "valor do AtividadeId é obrigatório");
    }

    public static AtividadeId novo() {
        return new AtividadeId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
