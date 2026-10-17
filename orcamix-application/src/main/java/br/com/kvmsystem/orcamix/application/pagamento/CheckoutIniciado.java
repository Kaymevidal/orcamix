package br.com.kvmsystem.orcamix.application.pagamento;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Objects;

/** Resultado do cadastro público: conta criada e URL do checkout. */
public record CheckoutIniciado(EstabelecimentoId estabelecimento, Plano plano, BigDecimal valor,
                               URI urlDoCheckout) {

    public CheckoutIniciado {
        Objects.requireNonNull(estabelecimento, "estabelecimento");
        Objects.requireNonNull(plano, "plano");
        Objects.requireNonNull(valor, "valor");
        Objects.requireNonNull(urlDoCheckout, "urlDoCheckout");
    }
}
