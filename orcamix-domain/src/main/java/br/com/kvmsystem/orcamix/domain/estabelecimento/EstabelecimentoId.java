package br.com.kvmsystem.orcamix.domain.estabelecimento;

import java.util.Objects;
import java.util.UUID;

/** Identidade de um {@link Estabelecimento}: o restaurante dono dos dados. */
public record EstabelecimentoId(UUID valor) {

    public EstabelecimentoId {
        Objects.requireNonNull(valor, "valor do EstabelecimentoId é obrigatório");
    }

    public static EstabelecimentoId novo() {
        return new EstabelecimentoId(UUID.randomUUID());
    }

    public static EstabelecimentoId de(String valor) {
        return new EstabelecimentoId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
