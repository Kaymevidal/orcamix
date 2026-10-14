package br.com.kvmsystem.orcamix.web.config;

import br.com.kvmsystem.orcamix.application.port.EnderecosPublicos;

import java.net.URI;

/** Os links do WhatsApp apontam para o endereço público configurado: {@code <url>/c/<token>} e {@code <url>/l/<token>}. */
public final class EnderecosPublicosPorConfiguracao implements EnderecosPublicos {

    private final String base;

    public EnderecosPublicosPorConfiguracao(String urlPublica) {
        this.base = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
    }

    @Override
    public URI paginaDeCotacao(String token) {
        return URI.create(base + "/c/" + token);
    }

    @Override
    public URI paginaDeContagem(String token) {
        return URI.create(base + "/l/" + token);
    }
}
