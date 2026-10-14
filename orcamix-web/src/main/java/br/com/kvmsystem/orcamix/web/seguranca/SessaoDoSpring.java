package br.com.kvmsystem.orcamix.web.seguranca;

import br.com.kvmsystem.orcamix.application.port.SessaoAtual;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAutor;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * O autor das ações do restaurante é quem está logado na requisição. Se o
 * restaurante da operação não for o da sessão, é bug: a ação falha inteira,
 * em vez de ficar registrada em nome de outra pessoa.
 */
public final class SessaoDoSpring implements SessaoAtual {

    @Override
    public Autor autorNo(EstabelecimentoId estabelecimento) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null || !(autenticacao.getPrincipal() instanceof UsuarioDaSessao usuario)) {
            throw new IllegalStateException("ação do restaurante sem usuário logado");
        }
        if (!usuario.restaurante().equals(estabelecimento)) {
            throw new IllegalStateException("usuário de " + usuario.restaurante()
                    + " agindo em " + estabelecimento);
        }
        return new Autor(TipoDeAutor.USUARIO, usuario.usuario(), usuario.nome());
    }
}
