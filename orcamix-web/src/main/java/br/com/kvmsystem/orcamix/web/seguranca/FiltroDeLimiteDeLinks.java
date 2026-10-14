package br.com.kvmsystem.orcamix.web.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Limite de requisições das páginas abertas por link (contagem do funcionário
 * e cotação do fornecedor), por IP. O token tem 128 bits e não se adivinha;
 * o limite existe para que ninguém use essas páginas, abertas ao mundo, para
 * sobrecarregar o servidor.
 */
public final class FiltroDeLimiteDeLinks extends OncePerRequestFilter {

    private final LimitadorDeTentativas limitador;
    private final int requisicoesPorMinuto;

    public FiltroDeLimiteDeLinks(LimitadorDeTentativas limitador, int requisicoesPorMinuto) {
        this.limitador = limitador;
        this.requisicoesPorMinuto = requisicoesPorMinuto;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        // getServletPath() vem vazio fora de um contêiner real (MockMvc): o caminho sai da URI
        String caminho = requisicao.getRequestURI().substring(requisicao.getContextPath().length());
        return !(caminho.startsWith("/l/") || caminho.startsWith("/c/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String chave = "link:" + requisicao.getRemoteAddr();
        limitador.registrar(chave);
        if (limitador.contar(chave) > requisicoesPorMinuto) {
            resposta.setStatus(429);
            resposta.setHeader("Retry-After", "60");
            resposta.setContentType("text/plain; charset=UTF-8");
            resposta.getOutputStream().write(
                    "Muitas tentativas em pouco tempo. Aguarde um minuto e abra o link de novo."
                            .getBytes(StandardCharsets.UTF_8));
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }
}
