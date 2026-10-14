package br.com.kvmsystem.orcamix.web.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Locale;

/**
 * Guarda a porta do login: antes de o Spring Security olhar e-mail e senha,
 * barra quem tentou demais e quem não resolveu o captcha.
 *
 * <ul>
 *   <li>por IP: toda tentativa conta, certa ou errada;</li>
 *   <li>por e-mail: conta a senha errada ({@link #registrarFalha}); um login
 *       certo zera ({@link #registrarSucesso});</li>
 *   <li>a resposta de "tentou demais" é a mesma para e-mail que existe e que
 *       não existe, para não revelar quem tem conta.</li>
 * </ul>
 */
public final class FiltroDeLogin extends OncePerRequestFilter {

    public static final String CAMPO_DO_CAPTCHA = "cf-turnstile-response";
    private static final int TAMANHO_MAXIMO_DA_CHAVE = 200;

    private final LimitadorDeTentativas limitador;
    private final VerificadorDeCaptcha captcha;
    private final int tentativasPorIp;
    private final int falhasPorEmail;

    public FiltroDeLogin(LimitadorDeTentativas limitador, VerificadorDeCaptcha captcha, int tentativasPorIp,
                         int falhasPorEmail) {
        this.limitador = limitador;
        this.captcha = captcha;
        this.tentativasPorIp = tentativasPorIp;
        this.falhasPorEmail = falhasPorEmail;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        // getServletPath() vem vazio fora de um contêiner real (MockMvc): o caminho sai da URI
        String caminho = requisicao.getRequestURI().substring(requisicao.getContextPath().length());
        return !("POST".equals(requisicao.getMethod()) && "/entrar".equals(caminho));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String ip = requisicao.getRemoteAddr();
        String chaveDoIp = "ip:" + ip;
        limitador.registrar(chaveDoIp);

        boolean tentouDemais = limitador.contar(chaveDoIp) > tentativasPorIp
                || limitador.atingiu(chaveDoEmail(requisicao.getParameter("email")), falhasPorEmail);
        if (tentouDemais) {
            resposta.sendRedirect(requisicao.getContextPath() + "/entrar?erro=limite");
            return;
        }
        if (!captcha.confere(requisicao.getParameter(CAMPO_DO_CAPTCHA), ip)) {
            resposta.sendRedirect(requisicao.getContextPath() + "/entrar?erro=captcha");
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }

    /** Senha errada para este e-mail. */
    public void registrarFalha(String email) {
        limitador.registrar(chaveDoEmail(email));
    }

    /** Login certo: as senhas erradas anteriores deste e-mail deixam de contar. */
    public void registrarSucesso(String email) {
        limitador.limpar(chaveDoEmail(email));
    }

    private static String chaveDoEmail(String email) {
        String normalizado = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (normalizado.length() > TAMANHO_MAXIMO_DA_CHAVE) {
            normalizado = normalizado.substring(0, TAMANHO_MAXIMO_DA_CHAVE);
        }
        return "email:" + normalizado;
    }
}
