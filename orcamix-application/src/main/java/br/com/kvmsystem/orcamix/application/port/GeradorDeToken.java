package br.com.kvmsystem.orcamix.application.port;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Gera o código que vai no link público do fornecedor e do funcionário. O link
 * não pede login, então o token é a única proteção: aleatório, nunca sequencial.
 */
public interface GeradorDeToken {

    String novo();

    /** 128 bits do {@link SecureRandom}, em Base64 URL-safe: 22 caracteres. */
    static GeradorDeToken seguro() {
        SecureRandom aleatorio = new SecureRandom();
        Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();
        return () -> {
            byte[] bytes = new byte[16];
            aleatorio.nextBytes(bytes);
            return base64.encodeToString(bytes);
        };
    }
}
