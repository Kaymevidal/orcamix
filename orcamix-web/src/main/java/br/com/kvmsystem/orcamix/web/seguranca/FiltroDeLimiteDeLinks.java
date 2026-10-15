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
 * e cotação do fornecedor), por IP e por token. O token tem 128 bits e não se
 * adivinha; o limite por IP impede que alguém use essas páginas, abertas ao
 * mundo, para sobrecarregar o servidor, e o limite por token impede que um link
 * vazado seja martelado de muitos IPs ao mesmo tempo.
 */
public final class FiltroDeLimiteDeLinks extends OncePerRequestFilter {

    private final LimitadorDeTentativas limitador;
    private final int porIp;
    private final int porToken;

    public FiltroDeLimiteDeLinks(LimitadorDeTentativas limitador, int porIp, int porToken) {
        this.limitador = limitador;
        this.porIp = porIp;
        this.porToken = porToken;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        String caminho = caminho(requisicao);
        return !(caminho.startsWith("/l/") || caminho.startsWith("/c/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        if (passou("ip:" + requisicao.getRemoteAddr(), porIp) && passou("token:" + token(requisicao), porToken)) {
            cadeia.doFilter(requisicao, resposta);
            return;
        }
        resposta.setStatus(429);
        resposta.setHeader("Retry-After", "60");
        resposta.setContentType("text/plain; charset=UTF-8");
        resposta.getOutputStream().write(
                "Muitas tentativas em pouco tempo. Aguarde um minuto e abra o link de novo."
                        .getBytes(StandardCharsets.UTF_8));
    }

    private boolean passou(String chave, int maximo) {
        limitador.registrar(chave);
        return limitador.contar(chave) <= maximo;
    }

    /** "/l/abc/x" → "abc". O "/l/" e o "/c/" do mesmo token contam juntos. */
    private static String token(HttpServletRequest requisicao) {
        String resto = caminho(requisicao).substring(3);
        int fim = resto.indexOf('/');
        return fim < 0 ? resto : resto.substring(0, fim);
    }

    /** getServletPath() vem vazio fora de um contêiner real (MockMvc): o caminho sai da URI. */
    private static String caminho(HttpServletRequest requisicao) {
        return requisicao.getRequestURI().substring(requisicao.getContextPath().length());
    }
}
