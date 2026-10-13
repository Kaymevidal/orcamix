package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

/** Quem vende o quê. O vínculo é a única coisa do cadastro que se apaga de verdade. */
public final class FornecedorItemRepositoryJdbc implements FornecedorItemRepository {

    private static final String SELECT = """
            select fornecedor_id, item_id, codigo_no_fornecedor, embalagem_minima
            from fornecedor_item
            where estabelecimento_id = :estabelecimento
            """;

    private final JdbcClient jdbc;

    public FornecedorItemRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<FornecedorItem> findAll(EstabelecimentoId estabelecimento) {
        return jdbc.sql(SELECT + " order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .query(FornecedorItemRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public List<FornecedorItem> findByFornecedor(EstabelecimentoId estabelecimento, FornecedorId fornecedor) {
        return jdbc.sql(SELECT + " and fornecedor_id = :fornecedor order by ordem")
                .param("estabelecimento", estabelecimento.valor())
                .param("fornecedor", fornecedor.valor())
                .query(FornecedorItemRepositoryJdbc::mapear)
                .list();
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, FornecedorItem vinculo) {
        jdbc.sql("""
                        insert into fornecedor_item (estabelecimento_id, fornecedor_id, item_id,
                                                     codigo_no_fornecedor, embalagem_minima)
                        values (:estabelecimento, :fornecedor, :item, :codigo, :embalagem)
                        on conflict (estabelecimento_id, fornecedor_id, item_id) do update set
                            codigo_no_fornecedor = excluded.codigo_no_fornecedor,
                            embalagem_minima = excluded.embalagem_minima
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .param("fornecedor", vinculo.fornecedor().valor())
                .param("item", vinculo.item().valor())
                .param("codigo", vinculo.codigoNoFornecedor(), Types.VARCHAR)
                .param("embalagem", vinculo.embalagemMinima())
                .update();
    }

    @Override
    public void delete(EstabelecimentoId estabelecimento, FornecedorId fornecedor, ItemId item) {
        jdbc.sql("""
                        delete from fornecedor_item
                        where estabelecimento_id = :estabelecimento and fornecedor_id = :fornecedor
                          and item_id = :item
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .param("fornecedor", fornecedor.valor())
                .param("item", item.valor())
                .update();
    }

    private static FornecedorItem mapear(ResultSet resultado, int linha) throws SQLException {
        return new FornecedorItem(
                new FornecedorId(Colunas.uuid(resultado, "fornecedor_id")),
                new ItemId(Colunas.uuid(resultado, "item_id")),
                resultado.getString("codigo_no_fornecedor"),
                resultado.getBigDecimal("embalagem_minima"));
    }
}
