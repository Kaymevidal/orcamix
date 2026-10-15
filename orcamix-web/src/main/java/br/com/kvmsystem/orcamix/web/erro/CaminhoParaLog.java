package br.com.kvmsystem.orcamix.web.erro;

import jakarta.servlet.http.HttpServletRequest;

import java.util.regex.Pattern;

/**
 * O caminho de uma requisição como pode ir para o log. Nas páginas por link o
 * token é o segredo que abre a página: no log ele vira {@code ***}, porque log
 * se copia, se manda para o suporte e fica guardado.
 */
final class CaminhoParaLog {

    private static final Pattern TOKEN_DE_LINK = Pattern.compile("^/([lc])/[^/?#]+");
    private static final int TAMANHO_MAXIMO = 200;

    private CaminhoParaLog() {
    }

    static String de(HttpServletRequest requisicao) {
        return semSegredo(semContexto(requisicao));
    }

    /** O caminho sem o context path: {@code getServletPath()} vem vazio fora de um contêiner real. */
    static String semContexto(HttpServletRequest requisicao) {
        String uri = requisicao.getRequestURI();
        String contexto = requisicao.getContextPath();
        return contexto != null && !contexto.isEmpty() && uri.startsWith(contexto)
                ? uri.substring(contexto.length())
                : uri;
    }

    static String semSegredo(String caminho) {
        if (caminho == null) {
            return "";
        }
        String limpo = TOKEN_DE_LINK.matcher(caminho).replaceFirst("/$1/***");
        return limpo.length() > TAMANHO_MAXIMO ? limpo.substring(0, TAMANHO_MAXIMO) + "…" : limpo;
    }

    /**
     * Texto que veio de quem digitou, numa linha só e curto: com quebra de linha
     * dá para forjar uma linha inteira no log, como se o sistema a tivesse escrito.
     */
    static String umaLinha(String texto) {
        if (texto == null) {
            return "";
        }
        String limpo = CONTROLE.matcher(texto).replaceAll("?");
        return limpo.length() > TAMANHO_MAXIMO ? limpo.substring(0, TAMANHO_MAXIMO) + "…" : limpo;
    }

    private static final Pattern CONTROLE = Pattern.compile("[\\p{Cntrl}\\u2028\\u2029]");

    static boolean paginaPorLink(HttpServletRequest requisicao) {
        String caminho = semContexto(requisicao);
        return caminho.startsWith("/l/") || caminho.startsWith("/c/");
    }
}
