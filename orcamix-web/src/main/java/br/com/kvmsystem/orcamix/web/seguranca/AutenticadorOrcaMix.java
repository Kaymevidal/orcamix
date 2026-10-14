package br.com.kvmsystem.orcamix.web.seguranca;

import br.com.kvmsystem.orcamix.application.conta.Autenticacao;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/**
 * Entrega o login por e-mail e senha ao caso de uso {@link Autenticacao},
 * que decide. Qualquer falha vira a mesma exceção, sem dizer o motivo.
 */
public final class AutenticadorOrcaMix implements AuthenticationProvider {

    private final Autenticacao autenticacao;

    public AutenticadorOrcaMix(Autenticacao autenticacao) {
        this.autenticacao = autenticacao;
    }

    @Override
    public Authentication authenticate(Authentication tentativa) throws AuthenticationException {
        String email = tentativa.getName();
        Object credenciais = tentativa.getCredentials();
        String senha = credenciais == null ? null : credenciais.toString();
        return autenticacao.entrar(email, senha)
                .<Authentication>map(logado -> UsernamePasswordAuthenticationToken.authenticated(
                        UsuarioDaSessao.de(logado), null, List.of(new SimpleGrantedAuthority("ROLE_RESTAURANTE"))))
                .orElseThrow(() -> new BadCredentialsException("e-mail ou senha incorretos"));
    }

    @Override
    public boolean supports(Class<?> tipo) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(tipo);
    }
}
