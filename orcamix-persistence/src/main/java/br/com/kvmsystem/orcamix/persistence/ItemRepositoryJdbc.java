package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Optional;

public final class ItemRepositoryJdbc implements ItemRepository {

    private static final String SELECT = """
            select id, descricao, unidade, categoria, local_estoque, consumo_semanal, ativo
            from item
            where estabelecimento_id = :estabelecimento
            """;

    private final JdbcClient jdbc;

    public ItemRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Item> findById(EstabelecimentoId estabelecimento, ItemId id) {
        return jdbc.sql(SELECT + " and id = :id")
                .param("estabelecimento", estabelecimento.valor())
                .param("id", id.valor())
                .query(ItemRepositoryJdbc::mapear)
                .optional();
    }

    @Override
    public List<Item> findAll(EstabelecimentoId estabelecimento) {
        return jdbc.sql(SELECT + " order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .query(ItemRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public List<Item> findByAtivoTrue(EstabelecimentoId estabelecimento) {
        return jdbc.sql(SELECT + " and ativo order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .query(ItemRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, Item item) {
        // a unidade não muda depois do cadastro, como no domínio
        int linhas = jdbc.sql("""
                        insert into item (id, estabelecimento_id, descricao, unidade, categoria, local_estoque,
                                          consumo_semanal, ativo)
                        values (:id, :estabelecimento, :descricao, :unidade, :categoria, :localEstoque,
                                :consumoSemanal, :ativo)
                        on conflict (id) do update set
                            descricao = excluded.descricao, categoria = excluded.categoria,
                            local_estoque = excluded.local_estoque, consumo_semanal = excluded.consumo_semanal,
                            ativo = excluded.ativo
                        where item.estabelecimento_id = excluded.estabelecimento_id
                        """)
                .param("id", item.id().valor())
                .param("estabelecimento", estabelecimento.valor())
                .param("descricao", item.descricao())
                .param("unidade", item.unidade().name())
                .param("categoria", item.categoria(), Types.VARCHAR)
                .param("localEstoque", item.localEstoque(), Types.VARCHAR)
                .param("consumoSemanal", item.consumoSemanal())
                .param("ativo", item.ativo())
                .update();
        Colunas.exigirDono(linhas, "item", item.id());
    }

    private static Item mapear(ResultSet resultado, int linha) throws SQLException {
        return new Item(
                new ItemId(Colunas.uuid(resultado, "id")),
                resultado.getString("descricao"),
                Unidade.valueOf(resultado.getString("unidade")),
                resultado.getString("categoria"),
                resultado.getString("local_estoque"),
                resultado.getBigDecimal("consumo_semanal"),
                resultado.getBoolean("ativo"));
    }
}
