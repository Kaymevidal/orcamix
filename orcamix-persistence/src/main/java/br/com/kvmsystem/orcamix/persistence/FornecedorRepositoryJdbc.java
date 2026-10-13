package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Optional;

public final class FornecedorRepositoryJdbc implements FornecedorRepository {

    private static final String SELECT = """
            select id, nome, telefone_whatsapp, email, observacoes, ativo
            from fornecedor
            where estabelecimento_id = :estabelecimento
            """;

    private final JdbcClient jdbc;

    public FornecedorRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Fornecedor> findById(EstabelecimentoId estabelecimento, FornecedorId id) {
        return jdbc.sql(SELECT + " and id = :id")
                .param("estabelecimento", estabelecimento.valor())
                .param("id", id.valor())
                .query(FornecedorRepositoryJdbc::mapear)
                .optional();
    }

    @Override
    public List<Fornecedor> findAll(EstabelecimentoId estabelecimento) {
        return jdbc.sql(SELECT + " order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .query(FornecedorRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public List<Fornecedor> findByAtivoTrue(EstabelecimentoId estabelecimento) {
        return jdbc.sql(SELECT + " and ativo order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .query(FornecedorRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, Fornecedor fornecedor) {
        int linhas = jdbc.sql("""
                        insert into fornecedor (id, estabelecimento_id, nome, telefone_whatsapp, email,
                                                observacoes, ativo)
                        values (:id, :estabelecimento, :nome, :telefone, :email, :observacoes, :ativo)
                        on conflict (id) do update set
                            nome = excluded.nome, telefone_whatsapp = excluded.telefone_whatsapp,
                            email = excluded.email, observacoes = excluded.observacoes, ativo = excluded.ativo
                        where fornecedor.estabelecimento_id = excluded.estabelecimento_id
                        """)
                .param("id", fornecedor.id().valor())
                .param("estabelecimento", estabelecimento.valor())
                .param("nome", fornecedor.nome())
                .param("telefone", fornecedor.telefoneWhatsapp())
                .param("email", fornecedor.email(), Types.VARCHAR)
                .param("observacoes", fornecedor.observacoes(), Types.VARCHAR)
                .param("ativo", fornecedor.ativo())
                .update();
        Colunas.exigirDono(linhas, "fornecedor", fornecedor.id());
    }

    private static Fornecedor mapear(ResultSet resultado, int linha) throws SQLException {
        return new Fornecedor(
                new FornecedorId(Colunas.uuid(resultado, "id")),
                resultado.getString("nome"),
                resultado.getString("telefone_whatsapp"),
                resultado.getString("email"),
                resultado.getString("observacoes"),
                resultado.getBoolean("ativo"));
    }
}
