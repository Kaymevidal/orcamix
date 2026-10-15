package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.UsuarioRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.Optional;

/** Usuários do sistema inteiro: a busca por e-mail (o login) é a consulta sem restaurante. */
public final class UsuarioRepositoryJdbc implements UsuarioRepository {

    private static final RowMapper<Usuario> USUARIO = (resultado, linha) -> new Usuario(
            new UsuarioId(Colunas.uuid(resultado, "id")),
            new EstabelecimentoId(Colunas.uuid(resultado, "estabelecimento_id")),
            resultado.getString("nome"),
            resultado.getString("email"),
            resultado.getString("senha_hash"),
            resultado.getBoolean("ativo"));

    private final JdbcClient jdbc;

    public UsuarioRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Usuario> findByEmail(String email) {
        return jdbc.sql("""
                        select id, estabelecimento_id, nome, email, senha_hash, ativo
                        from usuario where email = :email
                        """)
                .param("email", email)
                .query(USUARIO)
                .optional();
    }

    @Override
    public Optional<Usuario> findById(EstabelecimentoId estabelecimento, UsuarioId id) {
        return jdbc.sql("""
                        select id, estabelecimento_id, nome, email, senha_hash, ativo
                        from usuario where estabelecimento_id = :estabelecimento and id = :id
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .param("id", id.valor())
                .query(USUARIO)
                .optional();
    }

    @Override
    public void save(Usuario usuario) {
        // o e-mail e o restaurante não mudam, como no domínio
        int linhas = jdbc.sql("""
                        insert into usuario (id, estabelecimento_id, nome, email, senha_hash, ativo)
                        values (:id, :estabelecimento, :nome, :email, :senhaHash, :ativo)
                        on conflict (id) do update set
                            nome = excluded.nome, senha_hash = excluded.senha_hash, ativo = excluded.ativo
                        where usuario.estabelecimento_id = excluded.estabelecimento_id
                        """)
                .param("id", usuario.id().valor())
                .param("estabelecimento", usuario.estabelecimento().valor())
                .param("nome", usuario.nome())
                .param("email", usuario.email())
                .param("senhaHash", usuario.senhaHash())
                .param("ativo", usuario.ativo())
                .update();
        Colunas.exigirDono(linhas, "usuario", usuario.id());
    }
}
