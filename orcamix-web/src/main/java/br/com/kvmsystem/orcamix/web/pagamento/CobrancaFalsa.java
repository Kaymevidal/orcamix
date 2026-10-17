package br.com.kvmsystem.orcamix.web.pagamento;

import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import br.com.kvmsystem.orcamix.application.port.Cobranca;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Checkout local quando não há token do Mercado Pago (desenvolvimento e
 * testes). A URL aponta para a própria página de obrigado.
 */
public final class CobrancaFalsa implements Cobranca {

    private final AtomicInteger sequencia = new AtomicInteger();
    private final Map<String, StatusDaAssinatura> status = new ConcurrentHashMap<>();
    private final URI urlPublica;

    public CobrancaFalsa(URI urlPublica) {
        this.urlPublica = urlPublica;
    }

    @Override
    public Checkout criarCheckout(PedidoDeCheckout pedido) {
        String id = "teste-" + sequencia.incrementAndGet();
        status.put(id, StatusDaAssinatura.PENDENTE);
        return new Checkout(id, urlPublica.resolve("/assinar/obrigado?teste=" + id));
    }

    @Override
    public StatusExterno consultar(String idExterno) {
        return new StatusExterno(idExterno, status.getOrDefault(idExterno, StatusDaAssinatura.PENDENTE));
    }

    public void autorizar(String idExterno) {
        status.put(idExterno, StatusDaAssinatura.AUTORIZADA);
    }
}
