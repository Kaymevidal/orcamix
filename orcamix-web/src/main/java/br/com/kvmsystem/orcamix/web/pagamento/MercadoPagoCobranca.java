package br.com.kvmsystem.orcamix.web.pagamento;

import br.com.kvmsystem.orcamix.application.pagamento.Plano;
import br.com.kvmsystem.orcamix.application.pagamento.Precos;
import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import br.com.kvmsystem.orcamix.application.port.Cobranca;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Assinaturas do Mercado Pago ({@code /preapproval}). O access token fica só
 * na configuração; o caso de uso não conhece esta API.
 */
public final class MercadoPagoCobranca implements Cobranca {

    private static final URI API = URI.create("https://api.mercadopago.com");
    private static final Pattern CAMPO_TEXTO = Pattern.compile("\"(\\w+)\"\\s*:\\s*\"([^\"]*)\"");

    private final String accessToken;
    private final HttpClient http;

    public MercadoPagoCobranca(String accessToken) {
        this(accessToken, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
    }

    MercadoPagoCobranca(String accessToken, HttpClient http) {
        this.accessToken = Objects.requireNonNull(accessToken, "accessToken");
        if (accessToken.isBlank()) {
            throw new IllegalArgumentException("access token do Mercado Pago é obrigatório");
        }
        this.http = Objects.requireNonNull(http, "http");
    }

    @Override
    public Checkout criarCheckout(PedidoDeCheckout pedido) {
        String frequencia = pedido.plano() == Plano.ANUAL ? "years" : "months";
        String corpo = """
                {
                  "reason": %s,
                  "external_reference": %s,
                  "payer_email": %s,
                  "back_url": %s,
                  "status": "pending",
                  "auto_recurring": {
                    "frequency": 1,
                    "frequency_type": %s,
                    "transaction_amount": %s,
                    "currency_id": "BRL",
                    "free_trial": { "frequency": %d, "frequency_type": "days" }
                  }
                }
                """.formatted(
                jsonString("OrçaFood — plano " + pedido.plano().name().toLowerCase(Locale.ROOT)),
                jsonString(pedido.estabelecimento().valor().toString()),
                jsonString(pedido.emailDoPagador()),
                jsonString(pedido.urlDeRetorno().toString()),
                jsonString(frequencia),
                valorJson(pedido.valor()),
                // o mesmo número que a página de assinatura promete, e não "1 mês" (28 a 31 dias)
                Precos.DIAS_DE_TESTE);

        String resposta = post("/preapproval", corpo);
        String id = campo(resposta, "id");
        String url = campo(resposta, "init_point");
        if (url == null || url.isBlank()) {
            url = campo(resposta, "sandbox_init_point");
        }
        if (id == null || url == null || url.isBlank()) {
            throw new IllegalStateException("Mercado Pago não devolveu id/init_point da assinatura");
        }
        return new Checkout(id, URI.create(url));
    }

    @Override
    public StatusExterno consultar(String idExterno) {
        String resposta = get("/preapproval/" + idExterno);
        String id = campo(resposta, "id");
        return new StatusExterno(id != null ? id : idExterno, mapearStatus(campo(resposta, "status")));
    }

    private String post(String caminho, String corpo) {
        try {
            HttpRequest pedido = HttpRequest.newBuilder(API.resolve(caminho))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo))
                    .build();
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() >= 300) {
                throw new IllegalStateException("Mercado Pago HTTP " + resposta.statusCode() + ": "
                        + resumir(resposta.body()));
            }
            return resposta.body();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("falha ao falar com o Mercado Pago", e);
        }
    }

    private String get(String caminho) {
        try {
            HttpRequest pedido = HttpRequest.newBuilder(API.resolve(caminho))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET()
                    .build();
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() >= 300) {
                throw new IllegalStateException("Mercado Pago HTTP " + resposta.statusCode() + ": "
                        + resumir(resposta.body()));
            }
            return resposta.body();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("falha ao falar com o Mercado Pago", e);
        }
    }

    static StatusDaAssinatura mapearStatus(String status) {
        if (status == null) {
            return StatusDaAssinatura.PENDENTE;
        }
        return switch (status.toLowerCase(Locale.ROOT)) {
            case "authorized" -> StatusDaAssinatura.AUTORIZADA;
            case "paused" -> StatusDaAssinatura.PAUSADA;
            case "cancelled" -> StatusDaAssinatura.CANCELADA;
            default -> StatusDaAssinatura.PENDENTE;
        };
    }

    public static String campo(String json, String nome) {
        if (json == null) {
            return null;
        }
        Matcher m = CAMPO_TEXTO.matcher(json);
        while (m.find()) {
            if (nome.equals(m.group(1))) {
                return m.group(2);
            }
        }
        return null;
    }

    private static String jsonString(String valor) {
        return "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String valorJson(BigDecimal valor) {
        return valor.toPlainString();
    }

    private static String resumir(String corpo) {
        if (corpo == null) {
            return "";
        }
        return corpo.length() > 200 ? corpo.substring(0, 200) : corpo;
    }
}
