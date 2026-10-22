package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class HistoricoPrecoRepositoryJdbc implements HistoricoPrecoRepository {

    private final JdbcClient jdbc;

    public HistoricoPrecoRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Mais recente por data; na mesma data, vale o último que foi registrado. */
    @Override
    public Optional<BigDecimal> findUltimoPreco(EstabelecimentoId estabelecimento, ItemId item,
                                                FornecedorId fornecedor) {
        return jdbc.sql("""
                        select preco from historico_preco
                        where estabelecimento_id = :estabelecimento and item_id = :item
                          and fornecedor_id = :fornecedor
                        order by data desc, ordem desc
                        limit 1
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .param("item", item.valor())
                .param("fornecedor", fornecedor.valor())
                .query((resultado, linha) -> resultado.getBigDecimal("preco"))
                .optional();
    }

    @Override
    public Map<ItemId, BigDecimal> findUltimosPrecos(EstabelecimentoId estabelecimento) {
        Map<ItemId, BigDecimal> precos = new LinkedHashMap<>();
        jdbc.sql("""
                        select distinct on (item_id) item_id, preco from historico_preco
                        where estabelecimento_id = :estabelecimento
                        order by item_id, data desc, ordem desc
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .query((resultado, linha) -> Map.entry(new ItemId(Colunas.uuid(resultado, "item_id")),
                        resultado.getBigDecimal("preco")))
                .list()
                .forEach(par -> precos.put(par.getKey(), par.getValue()));
        return precos;
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, HistoricoPreco preco) {
        jdbc.sql("""
                        insert into historico_preco (estabelecimento_id, item_id, fornecedor_id, preco, data)
                        values (:estabelecimento, :item, :fornecedor, :preco, :data)
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .param("item", preco.item().valor())
                .param("fornecedor", preco.fornecedor().valor())
                .param("preco", preco.preco())
                .param("data", preco.data())
                .update();
    }
}
