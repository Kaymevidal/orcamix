package br.com.kvmsystem.compras.domain.pedido;

import java.util.Objects;
import java.util.UUID;

/** Identidade de um {@link Pedido}. */
public record PedidoId(UUID valor) {

    public PedidoId {
        Objects.requireNonNull(valor, "valor do PedidoId é obrigatório");
    }

    public static PedidoId novo() {
        return new PedidoId(UUID.randomUUID());
    }

    public static PedidoId de(String valor) {
        return new PedidoId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
