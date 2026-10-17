package br.com.kvmsystem.orcamix.web.publico;

import br.com.kvmsystem.orcamix.application.pagamento.Assinaturas;
import br.com.kvmsystem.orcamix.web.pagamento.MercadoPagoCobranca;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Notificações do Mercado Pago. Responde 200 rápido; o status vem de uma
 * consulta à API (nunca confia só no corpo do webhook).
 */
@Controller
class WebhookMercadoPagoController {

    private static final Logger LOG = LoggerFactory.getLogger(WebhookMercadoPagoController.class);

    private final Assinaturas assinaturas;

    WebhookMercadoPagoController(Assinaturas assinaturas) {
        this.assinaturas = assinaturas;
    }

    @PostMapping("/webhooks/mercadopago")
    @ResponseBody
    ResponseEntity<Void> receber(@RequestParam(required = false) String id,
                                 @RequestParam(name = "data.id", required = false) String dataId,
                                 @RequestBody(required = false) String corpo) {
        String idExterno = primeiroNaoVazio(dataId, id, MercadoPagoCobranca.campo(corpo, "id"));
        if (idExterno != null) {
            try {
                assinaturas.processarNotificacao(idExterno);
            } catch (RuntimeException e) {
                LOG.warn("webhook Mercado Pago: não atualizou assinatura {}: {}", idExterno, e.toString());
            }
        }
        return ResponseEntity.ok().build();
    }

    private static String primeiroNaoVazio(String... valores) {
        for (String valor : valores) {
            if (valor != null && !valor.isBlank()) {
                return valor;
            }
        }
        return null;
    }
}
