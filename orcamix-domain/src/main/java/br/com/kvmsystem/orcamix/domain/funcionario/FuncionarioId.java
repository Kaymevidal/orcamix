package br.com.kvmsystem.orcamix.domain.funcionario;

import java.util.Objects;
import java.util.UUID;

/** Identidade de um {@link Funcionario}. Tipada para não ser trocada por engano com a de um item ou fornecedor. */
public record FuncionarioId(UUID valor) {

    public FuncionarioId {
        Objects.requireNonNull(valor, "valor do FuncionarioId é obrigatório");
    }

    public static FuncionarioId novo() {
        return new FuncionarioId(UUID.randomUUID());
    }

    public static FuncionarioId de(String valor) {
        return new FuncionarioId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
