package br.com.kvmsystem.orcamix.web.seguranca;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Cloudflare Turnstile (grátis, sem cartão): o visitante resolve o desafio no
 * navegador, e o servidor confere a resposta com a chave secreta.
 *
 * <p>Falha fechada: se o Cloudflare não responde, ninguém entra. Para um
 * sistema de login que serve um restaurante, é melhor que deixar a porta
 * aberta sem captcha.
 */
public final class CaptchaTurnstile implements VerificadorDeCaptcha {

    static final String ENDERECO_PADRAO = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final Logger LOG = LoggerFactory.getLogger(CaptchaTurnstile.class);
    private static final Pattern SUCESSO = Pattern.compile("\"success\"\\s*:\\s*true");
    private static final int TAMANHO_MAXIMO_DA_RESPOSTA = 2048;

    private final String chaveDoSite;
    private final String chaveSecreta;
    private final URI endereco;
    private final HttpClient http;

    public CaptchaTurnstile(String chaveDoSite, String chaveSecreta) {
        this(chaveDoSite, chaveSecreta, URI.create(ENDERECO_PADRAO),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    CaptchaTurnstile(String chaveDoSite, String chaveSecreta, URI endereco, HttpClient http) {
        this.chaveDoSite = chaveDoSite;
        this.chaveSecreta = chaveSecreta;
        this.endereco = endereco;
        this.http = http;
    }

    @Override
    public boolean ativo() {
        return true;
    }

    @Override
    public String chaveDoSite() {
        return chaveDoSite;
    }

    @Override
    public boolean confere(String resposta, String ip) {
        if (resposta == null || resposta.isBlank() || resposta.length() > TAMANHO_MAXIMO_DA_RESPOSTA) {
            return false;
        }
        String corpo = "secret=" + codificar(chaveSecreta) + "&response=" + codificar(resposta)
                + (ip == null || ip.isBlank() ? "" : "&remoteip=" + codificar(ip));
        HttpRequest pedido = HttpRequest.newBuilder(endereco)
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(corpo))
                .build();
        try {
            HttpResponse<String> resultado = http.send(pedido, HttpResponse.BodyHandlers.ofString());
            return resultado.statusCode() == 200 && SUCESSO.matcher(resultado.body()).find();
        } catch (IOException e) {
            LOG.warn("não foi possível conferir o captcha no Cloudflare: {}", e.toString());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}
