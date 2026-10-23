package br.com.kvmsystem.orcamix.web.publico;

import br.com.kvmsystem.orcamix.application.pagamento.Assinaturas;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Landing page pública do OrçaFood (KVM System). */
@Controller
class LandingController {

    private final Assinaturas assinaturas;

    LandingController(Assinaturas assinaturas) {
        this.assinaturas = assinaturas;
    }

    @GetMapping("/")
    String inicio(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        if (usuario != null) {
            return "redirect:/semana";
        }
        modelo.addAttribute("precos", assinaturas.resumo());
        return "landing";
    }
}
