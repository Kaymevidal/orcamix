package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.pagamento.AcessoDaConta;
import br.com.kvmsystem.orcamix.web.erro.MensagemDeErro;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Para onde vai quem entrou, mas está com a assinatura pausada, cancelada ou sem pagamento confirmado. */
@Controller
class ContaInativaController {

    private final AcessoDaConta acesso;

    ContaInativaController(AcessoDaConta acesso) {
        this.acesso = acesso;
    }

    @GetMapping("/conta-inativa")
    String contaInativa(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        AcessoDaConta.Situacao situacao = acesso.situacao(usuario.restaurante());
        if (situacao.liberada()) {
            return "redirect:/semana";
        }
        Erro motivo = situacao.motivo().orElseThrow();
        modelo.addAttribute("erro", new MensagemDeErro(motivo.codigo(), motivo.mensagem(), motivo.comoResolver()));
        return "conta-inativa";
    }
}
