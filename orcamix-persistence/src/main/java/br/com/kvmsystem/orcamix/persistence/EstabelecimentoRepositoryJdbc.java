package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.ZoneId;
import java.util.Optional;

/** O restaurante em si: o id dele é o {@code estabelecimento_id} de todo o resto. */
public final class EstabelecimentoRepositoryJdbc implements EstabelecimentoRepository {

    private final JdbcClient jdbc;

    public EstabelecimentoRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Estabelecimento> findById(EstabelecimentoId id) {
        return jdbc.sql("select id, nome, fuso from estabelecimento where id = :id")
                .param("id", id.valor())
                .query((resultado, linha) -> new Estabelecimento(
                        new EstabelecimentoId(Colunas.uuid(resultado, "id")),
                        resultado.getString("nome"),
                        ZoneId.of(resultado.getString("fuso"))))
                .optional();
    }

    @Override
    public void save(Estabelecimento estabelecimento) {
        // o fuso não muda depois da criação, como no domínio
        jdbc.sql("""
                        insert into estabelecimento (id, nome, fuso)
                        values (:id, :nome, :fuso)
                        on conflict (id) do update set nome = excluded.nome
                        """)
                .param("id", estabelecimento.id().valor())
                .param("nome", estabelecimento.nome())
                .param("fuso", estabelecimento.fuso().getId())
                .update();
    }
}
