package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** O que todas as telas do restaurante mostram no topo: o nome dele e quem está logado. */
@ControllerAdvice
class ContextoDaPagina {

    private final EstabelecimentoRepository estabelecimentos;

    ContextoDaPagina(EstabelecimentoRepository estabelecimentos) {
        this.estabelecimentos = estabelecimentos;
    }

    @ModelAttribute("usuario")
    UsuarioDaSessao usuario(@AuthenticationPrincipal UsuarioDaSessao usuario) {
        return usuario;
    }

    @ModelAttribute("restaurante")
    Estabelecimento restaurante(@AuthenticationPrincipal UsuarioDaSessao usuario) {
        return usuario == null ? null : estabelecimentos.findById(usuario.restaurante()).orElse(null);
    }
}
