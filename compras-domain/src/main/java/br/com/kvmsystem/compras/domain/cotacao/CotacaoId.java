package br.com.kvmsystem.compras.domain.cotacao;

import java.util.Objects;
import java.util.UUID;

/** Identidade de uma {@link Cotacao}. */
public record CotacaoId(UUID valor) {

    public CotacaoId {
        Objects.requireNonNull(valor, "valor do CotacaoId é obrigatório");
    }

    public static CotacaoId novo() {
        return new CotacaoId(UUID.randomUUID());
    }

    public static CotacaoId de(String valor) {
        return new CotacaoId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
