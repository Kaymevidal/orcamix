package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;

import java.util.Optional;

/** Usuários do sistema inteiro: o e-mail é o login, então a busca por e-mail não tem restaurante. */
public interface UsuarioRepository {

    /** @param email já em minúsculas e sem espaços */
    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findById(EstabelecimentoId estabelecimento, UsuarioId id);

    void save(Usuario usuario);
}
