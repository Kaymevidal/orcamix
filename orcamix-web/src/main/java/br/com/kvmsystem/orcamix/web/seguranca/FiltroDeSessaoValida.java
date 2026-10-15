package br.com.kvmsystem.orcamix.web.seguranca;

import br.com.kvmsystem.orcamix.application.conta.Autenticacao;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * A cada requisição de quem está logado, confere se a sessão ainda vale: senha
 * redefinida ou usuário desativado derrubam as sessões abertas na hora, em vez
 * de esperar as duas horas da sessão.
 */
public final class FiltroDeSessaoValida extends OncePerRequestFilter {

    private final Autenticacao autenticacao;

    public FiltroDeSessaoValida(Autenticacao autenticacao) {
        this.autenticacao = autenticacao;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        String caminho = requisicao.getRequestURI().substring(requisicao.getContextPath().length());
        return caminho.startsWith("/css/") || caminho.startsWith("/js/") || caminho.startsWith("/img/")
                || caminho.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        Authentication autenticado = SecurityContextHolder.getContext().getAuthentication();
        if (autenticado != null && autenticado.getPrincipal() instanceof UsuarioDaSessao usuario
                && !autenticacao.continuaValida(usuario.comoLogado())) {
            HttpSession sessao = requisicao.getSession(false);
            if (sessao != null) {
                sessao.invalidate();
            }
            SecurityContextHolder.clearContext();
            String destino = requisicao.getContextPath() + "/entrar?erro=sessao";
            if (requisicao.getHeader("HX-Request") != null) {
                resposta.setHeader("HX-Redirect", destino);
                return;
            }
            resposta.sendRedirect(destino);
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }
}
