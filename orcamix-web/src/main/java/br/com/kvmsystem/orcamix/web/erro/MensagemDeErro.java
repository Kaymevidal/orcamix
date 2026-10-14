package br.com.kvmsystem.orcamix.web.erro;

import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;

/**
 * O que a tela mostra quando algo dá errado: o que aconteceu, o que fazer e um
 * código curto para o suporte. Nunca um stacktrace.
 */
public record MensagemDeErro(String codigo, String mensagem, String comoResolver) {

    public static MensagemDeErro de(ErroDeAplicacao erro) {
        return new MensagemDeErro(erro.codigo(), erro.mensagem(), erro.comoResolver());
    }
}
