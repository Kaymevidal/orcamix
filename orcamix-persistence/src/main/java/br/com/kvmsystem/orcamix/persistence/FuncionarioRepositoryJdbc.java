package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class FuncionarioRepositoryJdbc implements FuncionarioRepository {

    private static final String SELECT = """
            select id, nome, telefone_whatsapp, ativo
            from funcionario
            where estabelecimento_id = :estabelecimento
            """;

    private final JdbcClient jdbc;

    public FuncionarioRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Funcionario> findById(EstabelecimentoId estabelecimento, FuncionarioId id) {
        return jdbc.sql(SELECT + " and id = :id")
                .param("estabelecimento", estabelecimento.valor())
                .param("id", id.valor())
                .query(FuncionarioRepositoryJdbc::mapear)
                .optional();
    }

    @Override
    public List<Funcionario> findAll(EstabelecimentoId estabelecimento) {
        return jdbc.sql(SELECT + " order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .query(FuncionarioRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public List<Funcionario> findByAtivoTrue(EstabelecimentoId estabelecimento) {
        return jdbc.sql(SELECT + " and ativo order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .query(FuncionarioRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, Funcionario funcionario) {
        int linhas = jdbc.sql("""
                        insert into funcionario (id, estabelecimento_id, nome, telefone_whatsapp, ativo)
                        values (:id, :estabelecimento, :nome, :telefone, :ativo)
                        on conflict (id) do update set
                            nome = excluded.nome, telefone_whatsapp = excluded.telefone_whatsapp,
                            ativo = excluded.ativo
                        where funcionario.estabelecimento_id = excluded.estabelecimento_id
                        """)
                .param("id", funcionario.id().valor())
                .param("estabelecimento", estabelecimento.valor())
                .param("nome", funcionario.nome())
                .param("telefone", funcionario.telefoneWhatsapp())
                .param("ativo", funcionario.ativo())
                .update();
        Colunas.exigirDono(linhas, "funcionario", funcionario.id());
    }

    private static Funcionario mapear(ResultSet resultado, int linha) throws SQLException {
        return new Funcionario(
                new FuncionarioId(Colunas.uuid(resultado, "id")),
                resultado.getString("nome"),
                resultado.getString("telefone_whatsapp"),
                resultado.getBoolean("ativo"));
    }
}
