package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.usuario.Usuario;

import java.util.Optional;

/** Usuários do sistema inteiro: o e-mail é o login, então a busca por e-mail não tem restaurante. */
public interface UsuarioRepository {

    /** @param email já em minúsculas e sem espaços */
    Optional<Usuario> findByEmail(String email);

    void save(Usuario usuario);
}
