package br.com.kvmsystem.orcamix.web.seguranca;

/** Confere a resposta do captcha que o visitante resolveu na página de login. */
public interface VerificadorDeCaptcha {

    /** Se a página de login deve mostrar o captcha. */
    boolean ativo();

    /** Chave pública do widget, para a página de login. Vazia se o captcha está desligado. */
    String chaveDoSite();

    /**
     * @param resposta o que o widget devolveu ao visitante (campo {@code cf-turnstile-response})
     * @param ip       de onde veio a tentativa
     * @return falso se a resposta é vazia, inválida ou não deu para conferir: na dúvida, não entra
     */
    boolean confere(String resposta, String ip);
}
