package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import br.com.kvmsystem.orcamix.web.seguranca.VerificadorDeCaptcha;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/** A porta do sistema: a página de login, e a verificação de saúde para o servidor de hospedagem. */
@Controller
class EntradaController {

    private static final Map<String, String> MENSAGENS = Map.of(
            "credenciais", "E-mail ou senha incorretos.",
            "captcha", "Não foi possível confirmar que você não é um robô. Tente de novo.",
            "limite", "Muitas tentativas. Aguarde alguns minutos e tente de novo.",
            "expirou", "A página ficou aberta tempo demais. Digite de novo e entre.",
            "sessao", "Sua sessão terminou porque a senha foi trocada ou o acesso foi desativado. Entre de novo.");

    private final VerificadorDeCaptcha captcha;

    EntradaController(VerificadorDeCaptcha captcha) {
        this.captcha = captcha;
    }

    @GetMapping("/")
    String raiz() {
        return "redirect:/semana";
    }

    @GetMapping("/entrar")
    String entrar(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam(required = false) String erro,
                  @RequestParam(required = false) String saiu, Model modelo) {
        if (usuario != null) {
            return "redirect:/semana";
        }
        modelo.addAttribute("mensagemDeErro", erro == null ? null : MENSAGENS.get(erro));
        modelo.addAttribute("saiu", saiu != null);
        modelo.addAttribute("captchaAtivo", captcha.ativo());
        modelo.addAttribute("chaveDoCaptcha", captcha.chaveDoSite());
        return "entrar";
    }

    @GetMapping("/saude")
    @ResponseBody
    String saude() {
        return "ok";
    }
}
