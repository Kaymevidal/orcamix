package br.com.kvmsystem.orcamix.web.seguranca;

import br.com.kvmsystem.orcamix.application.conta.Autenticacao;
import br.com.kvmsystem.orcamix.application.pagamento.AcessoDaConta;
import br.com.kvmsystem.orcamix.web.config.PropriedadesOrcaMix;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;

/**
 * A segurança do restaurante: login por e-mail e senha com captcha e limite
 * de tentativas, sessão em cookie, proteção contra CSRF e cabeçalhos de
 * segurança. As páginas por link ({@code /l/**} e {@code /c/**}) ficam
 * abertas, sem login, com limite de requisições por IP e por token.
 */
@Configuration(proxyBeanMethods = false)
class SegurancaConfig {

    private static final Logger LOG = LoggerFactory.getLogger(SegurancaConfig.class);
    private static final int MAXIMO_DE_CHAVES_NA_MEMORIA = 50_000;

    /**
     * O Turnstile roda num iframe do Cloudflare, e o resto da página só carrega
     * o que é do próprio site. Nenhum script ou estilo inline.
     */
    private static final String POLITICA_DE_CONTEUDO = String.join("; ",
            "default-src 'self'",
            "script-src 'self' https://challenges.cloudflare.com",
            "frame-src https://challenges.cloudflare.com",
            "connect-src 'self' https://challenges.cloudflare.com",
            "style-src 'self'",
            "img-src 'self' data:",
            "font-src 'self'",
            "object-src 'none'",
            "form-action 'self'",
            "base-uri 'self'",
            "frame-ancestors 'none'");

    @Bean
    VerificadorDeCaptcha verificadorDeCaptcha(PropriedadesOrcaMix propriedades) {
        PropriedadesOrcaMix.Captcha captcha = propriedades.captcha();
        if (captcha.desligado()) {
            LOG.warn("CAPTCHA DESLIGADO (orcamix.captcha.modo=desligado). Use só em desenvolvimento e testes: "
                    + "em produção o login fica sem proteção contra robôs.");
            return new CaptchaDesligado();
        }
        if (captcha.siteKey().isBlank() || captcha.secret().isBlank()) {
            throw new IllegalStateException("O captcha está ligado, mas faltam as chaves do Cloudflare Turnstile: "
                    + "configure ORCAMIX_TURNSTILE_SITE_KEY e ORCAMIX_TURNSTILE_SECRET "
                    + "(ou, só em desenvolvimento, ORCAMIX_CAPTCHA=desligado).");
        }
        return new CaptchaTurnstile(captcha.siteKey(), captcha.secret());
    }

    @Bean
    AuthenticationProvider autenticadorOrcaMix(Autenticacao autenticacao) {
        return new AutenticadorOrcaMix(autenticacao);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http, AuthenticationProvider autenticador,
                                          VerificadorDeCaptcha captcha, Clock relogio,
                                          PropriedadesOrcaMix propriedades, Autenticacao contas,
                                          AcessoDaConta acesso)
            throws Exception {
        PropriedadesOrcaMix.Limites limites = propriedades.limites();
        FiltroDeLogin filtroDeLogin = new FiltroDeLogin(
                new LimitadorDeTentativas(relogio, limites.janelaDoLogin(), MAXIMO_DE_CHAVES_NA_MEMORIA),
                captcha, limites.loginPorIp(), limites.falhasPorEmail());
        FiltroDeLimiteDeLinks filtroDeLinks = new FiltroDeLimiteDeLinks(
                new LimitadorDeTentativas(relogio, Duration.ofMinutes(1), MAXIMO_DE_CHAVES_NA_MEMORIA),
                limites.requisicoesDeLinkPorMinuto(), limites.requisicoesPorTokenPorMinuto());

        http
                .authenticationProvider(autenticador)
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers("/", "/assinar", "/assinar/**", "/webhooks/mercadopago",
                                "/entrar", "/saude", "/privacidade", "/termos", "/reembolso", "/error", "/l/**", "/c/**",
                                "/css/**", "/js/**", "/fonts/**", "/img/**", "/favicon.ico").permitAll()
                        .anyRequest().authenticated())
                .formLogin(login -> login
                        .loginPage("/entrar")
                        .loginProcessingUrl("/entrar")
                        .usernameParameter("email")
                        .passwordParameter("senha")
                        .successHandler((requisicao, resposta, autenticacao) -> {
                            filtroDeLogin.registrarSucesso(requisicao.getParameter("email"));
                            resposta.sendRedirect(requisicao.getContextPath() + "/semana");
                        })
                        .failureHandler((requisicao, resposta, excecao) -> {
                            filtroDeLogin.registrarFalha(requisicao.getParameter("email"));
                            resposta.sendRedirect(requisicao.getContextPath() + "/entrar?erro=credenciais");
                        }))
                .logout(logout -> logout
                        .logoutUrl("/sair")
                        .logoutSuccessUrl("/entrar?saiu"))
                // o link já é o segredo; o webhook do Mercado Pago não manda token CSRF
                .csrf(csrf -> csrf.ignoringRequestMatchers("/l/**", "/c/**", "/webhooks/mercadopago"))
                .exceptionHandling(excecoes -> excecoes.accessDeniedHandler(SegurancaConfig::acessoNegado))
                .headers(cabecalhos -> cabecalhos
                        .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_DE_CONTEUDO))
                        // o token vai na URL do link: nunca sai do site pelo Referer
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN))
                        .frameOptions(frame -> frame.deny())
                        // nenhuma tela usa câmera, microfone, localização ou pagamento pelo navegador
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                                "camera=(), microphone=(), geolocation=(), payment=(), usb=()"))
                        // a janela do wa.me aberta por um link não alcança esta página
                        .addHeaderWriter(new StaticHeadersWriter("Cross-Origin-Opener-Policy", "same-origin")))
                .addFilterBefore(filtroDeLinks, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(filtroDeLogin, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new FiltroDeSessaoValida(contas), AuthorizationFilter.class)
                .addFilterBefore(new FiltroDeAssinatura(acesso), AuthorizationFilter.class);
        return http.build();
    }

    /**
     * Formulário aberto por mais tempo que a sessão chega com o token CSRF
     * vencido. No login e no "sair" isso não é ataque nenhum: volta para a
     * tela de entrar. No resto, a tela de erro explica; com htmx, a página
     * recarrega, porque o htmx não mostra resposta de erro.
     */
    private static void acessoNegado(HttpServletRequest requisicao, HttpServletResponse resposta,
                                     AccessDeniedException negado) throws IOException, ServletException {
        if (negado instanceof CsrfException) {
            String contexto = requisicao.getContextPath();
            String caminho = requisicao.getRequestURI().substring(contexto.length());
            if ("/entrar".equals(caminho)) {
                resposta.sendRedirect(contexto + "/entrar?erro=expirou");
                return;
            }
            if ("/sair".equals(caminho)) {
                resposta.sendRedirect(contexto + "/entrar?saiu");
                return;
            }
            if (requisicao.getHeader("HX-Request") != null) {
                resposta.setHeader("HX-Refresh", "true");
            }
        }
        new AccessDeniedHandlerImpl().handle(requisicao, resposta, negado);
    }
}
