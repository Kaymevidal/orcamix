package br.com.kvmsystem.orcamix.web.seguranca;

import br.com.kvmsystem.orcamix.application.pagamento.AcessoDaConta;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Quem está logado num restaurante com assinatura pausada, cancelada ou com o pagamento
 * nunca confirmado só vê a tela de "conta inativa", em vez das telas do sistema. As
 * páginas por link (funcionário e fornecedor) e o que é público não passam por aqui.
 */
public final class FiltroDeAssinatura extends OncePerRequestFilter {

    public static final String TELA_DE_CONTA_INATIVA = "/conta-inativa";

    /** Caminhos que continuam abertos a quem está bloqueado (sair, ler as políticas, arquivos da página). */
    private static final List<String> LIBERADOS = List.of(
            TELA_DE_CONTA_INATIVA, "/sair", "/saude", "/privacidade", "/termos", "/reembolso", "/error",
            "/l/", "/c/", "/webhooks/", "/css/", "/js/", "/img/", "/fonts/", "/favicon.ico");

    private final AcessoDaConta acesso;

    public FiltroDeAssinatura(AcessoDaConta acesso) {
        this.acesso = acesso;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        String caminho = requisicao.getRequestURI().substring(requisicao.getContextPath().length());
        return LIBERADOS.stream().anyMatch(caminho::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        Authentication autenticado = SecurityContextHolder.getContext().getAuthentication();
        if (autenticado != null && autenticado.getPrincipal() instanceof UsuarioDaSessao usuario
                && !acesso.situacao(usuario.restaurante()).liberada()) {
            String destino = requisicao.getContextPath() + TELA_DE_CONTA_INATIVA;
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
