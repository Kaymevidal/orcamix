package br.com.kvmsystem.orcamix.web.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Tudo o que muda de um ambiente para outro, em {@code orcamix.*}. Os valores
 * vêm de variáveis de ambiente (veja {@code application.properties}); segredo
 * nunca fica no código.
 *
 * @param urlPublica endereço do site na internet, sem barra no final. É com ele
 *                   que os links do WhatsApp são montados
 */
@ConfigurationProperties("orcamix")
public record PropriedadesOrcaMix(
        @DefaultValue("http://localhost:8080") String urlPublica,
        @DefaultValue("") String mercadopagoAccessToken,
        @DefaultValue Captcha captcha,
        @DefaultValue Limites limites,
        @DefaultValue Empresa empresa) {

    /**
     * Quem vende o OrçaFood, como a lei exige mostrar ao cliente (Decreto 7.962/2013, art. 2º; CDC, art. 31).
     * Tudo vem de configuração, nunca do código: o CNPJ ainda está sendo aberto. Enquanto faltar razão social,
     * CNPJ ou endereço, o cadastro público com cobrança fica fechado ({@link #completa()}).
     *
     * @param email      canal de atendimento e do titular dos dados
     * @param encarregado nome de quem responde pelos dados pessoais (LGPD, art. 41); pode ficar vazio
     */
    public record Empresa(@DefaultValue("") String razaoSocial, @DefaultValue("") String cnpj,
                          @DefaultValue("") String endereco, @DefaultValue("") String encarregado,
                          @DefaultValue("kvmsystemm@gmail.com") String email) {

        public boolean completa() {
            return !razaoSocial.isBlank() && !cnpj.isBlank() && !endereco.isBlank();
        }

        public boolean temEncarregado() {
            return !encarregado.isBlank();
        }
    }

    /**
     * @param modo     {@code turnstile} (Cloudflare Turnstile, o normal) ou {@code desligado}
     *                 (só para desenvolvimento e testes: a aplicação avisa no log)
     * @param siteKey  chave pública do widget, que vai na página de login
     * @param secret   chave secreta, usada só pelo servidor para conferir a resposta
     */
    public record Captcha(@DefaultValue("turnstile") String modo, @DefaultValue("") String siteKey,
                          @DefaultValue("") String secret) {

        public boolean desligado() {
            return "desligado".equalsIgnoreCase(modo);
        }
    }

    /**
     * @param janelaDoLogin       período em que as tentativas de login são contadas
     * @param loginPorIp          tentativas de login (certas ou erradas) por IP na janela
     * @param falhasPorEmail      senhas erradas para o mesmo e-mail na janela
     * @param requisicoesDeLinkPorMinuto páginas de link (funcionário e fornecedor) por IP por minuto
     * @param requisicoesPorTokenPorMinuto o mesmo link, de qualquer IP, por minuto: uma pessoa
     *                                     abrindo e enviando a página não chega perto disso
     */
    public record Limites(@DefaultValue("15m") Duration janelaDoLogin,
                          @DefaultValue("30") int loginPorIp,
                          @DefaultValue("5") int falhasPorEmail,
                          @DefaultValue("120") int requisicoesDeLinkPorMinuto,
                          @DefaultValue("30") int requisicoesPorTokenPorMinuto) {
    }
}
