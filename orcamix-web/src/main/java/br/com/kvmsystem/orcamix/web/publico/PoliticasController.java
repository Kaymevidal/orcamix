package br.com.kvmsystem.orcamix.web.publico;

import br.com.kvmsystem.orcamix.application.pagamento.Assinaturas;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Política de privacidade e termos de uso: abertos a qualquer pessoa, logada ou não. */
@Controller
class PoliticasController {

    private final Assinaturas assinaturas;

    PoliticasController(Assinaturas assinaturas) {
        this.assinaturas = assinaturas;
    }

    @GetMapping("/privacidade")
    String privacidade() {
        return "privacidade";
    }

    @GetMapping("/reembolso")
    String reembolso(Model modelo) {
        modelo.addAttribute("precos", assinaturas.resumo());
        return "reembolso";
    }

    /** Os preços vêm de {@code Precos}, para o texto nunca divergir do que a página de assinatura cobra. */
    @GetMapping("/termos")
    String termos(Model modelo) {
        modelo.addAttribute("precos", assinaturas.resumo());
        return "termos";
    }
}
