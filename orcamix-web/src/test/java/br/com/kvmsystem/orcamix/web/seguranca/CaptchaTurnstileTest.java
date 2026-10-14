package br.com.kvmsystem.orcamix.web.seguranca;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** O Turnstile conferido contra um servidor local que imita o do Cloudflare. */
class CaptchaTurnstileTest {

    private HttpServer servidor;
    private final AtomicReference<String> corpoRecebido = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String resposta = "{\"success\": true}";

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/siteverify", troca -> {
            corpoRecebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] corpo = resposta.getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(status, corpo.length);
            troca.getResponseBody().write(corpo);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private CaptchaTurnstile captcha() {
        URI endereco = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/siteverify");
        return new CaptchaTurnstile("chave-do-site", "segredo", endereco, HttpClient.newHttpClient());
    }

    @Test
    void respostaValidaPassaEMandaOSegredoERespostaAoCloudflare() {
        assertThat(captcha().confere("resposta do visitante", "203.0.113.7")).isTrue();

        assertThat(corpoRecebido.get())
                .contains("secret=segredo")
                .contains("response=resposta+do+visitante")
                .contains("remoteip=203.0.113.7");
    }

    @Test
    void respostaRecusadaNaoPassa() {
        resposta = "{\"success\": false, \"error-codes\": [\"invalid-input-response\"]}";

        assertThat(captcha().confere("qualquer", "203.0.113.7")).isFalse();
    }

    @Test
    void servidorComErroNaoPassa() {
        status = 500;

        assertThat(captcha().confere("qualquer", "203.0.113.7")).isFalse();
    }

    @Test
    void semConexaoNaoPassa() {
        CaptchaTurnstile semServidor = new CaptchaTurnstile("chave", "segredo",
                URI.create("http://127.0.0.1:1/siteverify"), HttpClient.newHttpClient());

        assertThat(semServidor.confere("qualquer", "203.0.113.7")).isFalse();
    }

    @Test
    void respostaVaziaOuGiganteNemChegaAoCloudflare() {
        CaptchaTurnstile captcha = captcha();

        assertThat(captcha.confere(null, "203.0.113.7")).isFalse();
        assertThat(captcha.confere("   ", "203.0.113.7")).isFalse();
        assertThat(captcha.confere("x".repeat(5000), "203.0.113.7")).isFalse();
        assertThat(corpoRecebido.get()).isNull();
    }
}
