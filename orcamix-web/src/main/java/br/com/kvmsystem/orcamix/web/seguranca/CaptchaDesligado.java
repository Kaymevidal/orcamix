package br.com.kvmsystem.orcamix.web.seguranca;

/**
 * Sem captcha: aceita qualquer resposta. Só para desenvolvimento e testes —
 * a aplicação registra um aviso no log quando sobe assim.
 */
public final class CaptchaDesligado implements VerificadorDeCaptcha {

    @Override
    public boolean ativo() {
        return false;
    }

    @Override
    public String chaveDoSite() {
        return "";
    }

    @Override
    public boolean confere(String resposta, String ip) {
        return true;
    }
}
