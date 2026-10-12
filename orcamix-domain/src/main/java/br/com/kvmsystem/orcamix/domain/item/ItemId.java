package br.com.kvmsystem.orcamix.domain.item;

import java.util.Objects;
import java.util.UUID;

/** Identidade de um {@link Item}. Tipada para não ser trocada por engano com a de um fornecedor. */
public record ItemId(UUID valor) {

    public ItemId {
        Objects.requireNonNull(valor, "valor do ItemId é obrigatório");
    }

    public static ItemId novo() {
        return new ItemId(UUID.randomUUID());
    }

    public static ItemId de(String valor) {
        return new ItemId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
