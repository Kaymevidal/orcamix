package br.com.kvmsystem.compras.domain.fornecedor;

import java.util.Objects;
import java.util.UUID;

/** Identidade de um {@link Fornecedor}. Tipada para não ser trocada por engano com a de um item. */
public record FornecedorId(UUID valor) {

    public FornecedorId {
        Objects.requireNonNull(valor, "valor do FornecedorId é obrigatório");
    }

    public static FornecedorId novo() {
        return new FornecedorId(UUID.randomUUID());
    }

    public static FornecedorId de(String valor) {
        return new FornecedorId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
