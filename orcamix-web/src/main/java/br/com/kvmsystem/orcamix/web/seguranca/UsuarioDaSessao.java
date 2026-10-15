package br.com.kvmsystem.orcamix.web.seguranca;

import br.com.kvmsystem.orcamix.application.conta.UsuarioLogado;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;

import java.io.Serializable;
import java.util.UUID;

/**
 * Quem está logado, como fica na sessão. Guarda só o necessário e é
 * serializável: a sessão pode ser gravada ou replicada. Daqui vem o
 * restaurante de toda operação — nunca de um parâmetro da requisição.
 */
public record UsuarioDaSessao(UUID usuario, UUID estabelecimento, String nome, String carimbo)
        implements Serializable {

    private static final long serialVersionUID = 2L;

    public static UsuarioDaSessao de(UsuarioLogado logado) {
        return new UsuarioDaSessao(logado.usuario().valor(), logado.estabelecimento().valor(), logado.nome(),
                logado.carimbo());
    }

    public EstabelecimentoId restaurante() {
        return new EstabelecimentoId(estabelecimento);
    }

    UsuarioLogado comoLogado() {
        return new UsuarioLogado(new UsuarioId(usuario), restaurante(), nome, carimbo);
    }
}
