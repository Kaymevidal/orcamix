package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.application.pagamento.Plano;
import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.math.BigDecimal;
import java.net.URI;

/**
 * Porta para o meio de pagamento (hoje Mercado Pago). O domínio e os casos de
 * uso não conhecem a API do provedor.
 */
public interface Cobranca {

    Checkout criarCheckout(PedidoDeCheckout pedido);

    StatusExterno consultar(String idExterno);

    record PedidoDeCheckout(EstabelecimentoId estabelecimento, String emailDoPagador, Plano plano,
                            BigDecimal valor, URI urlDeRetorno) {
    }

    record Checkout(String idExterno, URI url) {
    }

    record StatusExterno(String idExterno, StatusDaAssinatura status) {
    }
}
