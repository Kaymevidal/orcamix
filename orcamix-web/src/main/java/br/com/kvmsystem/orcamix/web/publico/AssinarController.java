package br.com.kvmsystem.orcamix.web.publico;

import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.pagamento.Assinaturas;
import br.com.kvmsystem.orcamix.application.pagamento.CheckoutIniciado;
import br.com.kvmsystem.orcamix.application.pagamento.Plano;
import br.com.kvmsystem.orcamix.application.pagamento.TextosLegais;
import br.com.kvmsystem.orcamix.web.config.PropriedadesOrcaMix;
import br.com.kvmsystem.orcamix.web.seguranca.FiltroDeLogin;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import br.com.kvmsystem.orcamix.web.seguranca.VerificadorDeCaptcha;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Cadastro público + redirecionamento ao checkout do Mercado Pago. */
@Controller
class AssinarController {

    private final Assinaturas assinaturas;
    private final VerificadorDeCaptcha captcha;
    private final PropriedadesOrcaMix.Empresa empresa;

    AssinarController(Assinaturas assinaturas, VerificadorDeCaptcha captcha, PropriedadesOrcaMix propriedades) {
        this.assinaturas = assinaturas;
        this.captcha = captcha;
        this.empresa = propriedades.empresa();
    }

    @GetMapping("/assinar")
    String formulario(@AuthenticationPrincipal UsuarioDaSessao usuario,
                      @RequestParam(required = false) String plano, Model modelo) {
        if (usuario != null) {
            return "redirect:/semana";
        }
        if (!empresa.completa()) {
            // sem razão social, CNPJ e endereço não se vende: o decreto 7.962/2013 exige mostrar quem vende
            return "assinar-fechado";
        }
        modelo.addAttribute("precos", assinaturas.resumo());
        modelo.addAttribute("plano", "ANUAL".equalsIgnoreCase(plano) ? "ANUAL" : "MENSAL");
        modelo.addAttribute("captchaAtivo", captcha.ativo());
        modelo.addAttribute("chaveDoCaptcha", captcha.chaveDoSite());
        return "assinar";
    }

    @PostMapping("/assinar")
    String iniciar(@RequestParam String restaurante, @RequestParam String nome, @RequestParam String email,
                   @RequestParam String senha, @RequestParam String plano,
                   @RequestParam(required = false) String aceite,
                   @RequestParam(name = FiltroDeLogin.CAMPO_DO_CAPTCHA, required = false) String respostaCaptcha,
                   HttpServletRequest requisicao, RedirectAttributes flash) {
        if (!empresa.completa()) {
            return "redirect:/assinar";
        }
        if (!"sim".equals(aceite)) {
            flash.addFlashAttribute("erro", "Para criar a conta, aceite os termos de uso e a política de privacidade.");
            return "redirect:/assinar?plano=" + plano;
        }
        if (!captcha.confere(respostaCaptcha, requisicao.getRemoteAddr())) {
            flash.addFlashAttribute("erro", "Não foi possível confirmar que você não é um robô. Tente de novo.");
            return "redirect:/assinar?plano=" + plano;
        }
        Plano escolhido;
        try {
            escolhido = Plano.valueOf(plano == null ? "" : plano.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("erro", "Escolha o plano mensal ou o anual.");
            return "redirect:/assinar";
        }
        try {
            CheckoutIniciado checkout = assinaturas.iniciar(restaurante, nome, email, senha, escolhido,
                    TextosLegais.VERSAO);
            return "redirect:" + checkout.urlDoCheckout();
        } catch (ErroDeAplicacao e) {
            flash.addFlashAttribute("erro", e.erro().mensagem() + " " + e.erro().comoResolver());
            flash.addFlashAttribute("codigo", e.erro().codigo());
            return "redirect:/assinar?plano=" + escolhido.name();
        }
    }

    @GetMapping("/assinar/obrigado")
    String obrigado(Model modelo) {
        return "assinar-obrigado";
    }
}
