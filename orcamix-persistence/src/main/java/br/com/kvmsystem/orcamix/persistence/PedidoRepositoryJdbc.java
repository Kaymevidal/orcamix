package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.PedidoRepository;
import br.com.kvmsystem.orcamix.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoItem;
import br.com.kvmsystem.orcamix.domain.pedido.StatusPedido;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** O pedido com seus itens, lido e gravado junto. A leitura trava a linha do pedido. */
public final class PedidoRepositoryJdbc implements PedidoRepository {

    private record Cabecalho(UUID id, UUID cotacao, UUID fornecedor, LocalDate data, StatusPedido status) {
    }

    private static final String CABECALHO = """
            select id, cotacao_id, fornecedor_id, data, status
            from pedido
            where estabelecimento_id = :estabelecimento
            """;

    private final JdbcClient jdbc;
    private final TransactionOperations transacao;

    public PedidoRepositoryJdbc(JdbcClient jdbc, TransactionOperations transacao) {
        this.jdbc = jdbc;
        this.transacao = transacao;
    }

    @Override
    public Optional<Pedido> findById(EstabelecimentoId estabelecimento, PedidoId id) {
        return jdbc.sql(CABECALHO + " and id = :id for update")
                .param("estabelecimento", estabelecimento.valor())
                .param("id", id.valor())
                .query(PedidoRepositoryJdbc::cabecalho)
                .optional()
                .map(cabecalho -> montar(estabelecimento, cabecalho));
    }

    @Override
    public List<Pedido> findByCotacao(EstabelecimentoId estabelecimento, CotacaoId cotacao) {
        return jdbc.sql(CABECALHO + " and cotacao_id = :cotacao order by ordem for update")
                .param("estabelecimento", estabelecimento.valor())
                .param("cotacao", cotacao.valor())
                .query(PedidoRepositoryJdbc::cabecalho)
                .list()
                .stream()
                .map(cabecalho -> montar(estabelecimento, cabecalho))
                .toList();
    }

    /** A compra mais recente é a da cotação cujo último pedido foi gravado por último. */
    @Override
    public List<Pedido> findUltimasCompras(EstabelecimentoId estabelecimento, int compras) {
        return jdbc.sql("""
                        with compras as (
                            select cotacao_id, max(ordem) as ultima
                            from pedido
                            where estabelecimento_id = :estabelecimento
                            group by cotacao_id
                            order by ultima desc
                            limit :compras
                        )
                        select p.id, p.cotacao_id, p.fornecedor_id, p.data, p.status
                        from pedido p
                        join compras c on c.cotacao_id = p.cotacao_id
                        where p.estabelecimento_id = :estabelecimento
                        order by c.ultima desc, p.ordem
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .param("compras", compras)
                .query(PedidoRepositoryJdbc::cabecalho)
                .list()
                .stream()
                .map(cabecalho -> montar(estabelecimento, cabecalho))
                .toList();
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, Pedido pedido) {
        transacao.executeWithoutResult(status -> {
            UUID restaurante = estabelecimento.valor();
            UUID id = pedido.id().valor();

            // a cotação, o fornecedor, a data e os itens não mudam depois de gerado, como no domínio
            int linhas = jdbc.sql("""
                            insert into pedido (id, estabelecimento_id, cotacao_id, fornecedor_id, data, status)
                            values (:id, :estabelecimento, :cotacao, :fornecedor, :data, :status)
                            on conflict (id) do update set status = excluded.status
                            where pedido.estabelecimento_id = excluded.estabelecimento_id
                            """)
                    .param("id", id)
                    .param("estabelecimento", restaurante)
                    .param("cotacao", pedido.cotacao().valor())
                    .param("fornecedor", pedido.fornecedor().valor())
                    .param("data", pedido.data())
                    .param("status", pedido.status().name())
                    .update();
            Colunas.exigirDono(linhas, "pedido", pedido.id());

            jdbc.sql("delete from pedido_item where estabelecimento_id = :estabelecimento and pedido_id = :pedido")
                    .param("estabelecimento", restaurante)
                    .param("pedido", id)
                    .update();
            int posicao = 0;
            for (PedidoItem item : pedido.itens()) {
                jdbc.sql("""
                                insert into pedido_item (estabelecimento_id, pedido_id, item_id, posicao,
                                                         quantidade, preco_unitario, origem)
                                values (:estabelecimento, :pedido, :item, :posicao,
                                        :quantidade, :preco, :origem)
                                """)
                        .param("estabelecimento", restaurante)
                        .param("pedido", id)
                        .param("item", item.item().valor())
                        .param("posicao", posicao++)
                        .param("quantidade", item.quantidade())
                        .param("preco", item.precoUnitario())
                        .param("origem", item.origem().name())
                        .update();
            }
        });
    }

    private static Cabecalho cabecalho(ResultSet resultado, int linha) throws SQLException {
        return new Cabecalho(
                Colunas.uuid(resultado, "id"),
                Colunas.uuid(resultado, "cotacao_id"),
                Colunas.uuid(resultado, "fornecedor_id"),
                Colunas.data(resultado, "data"),
                StatusPedido.valueOf(resultado.getString("status")));
    }

    private Pedido montar(EstabelecimentoId estabelecimento, Cabecalho cabecalho) {
        List<PedidoItem> itens = jdbc.sql("""
                        select item_id, quantidade, preco_unitario, origem from pedido_item
                        where estabelecimento_id = :estabelecimento and pedido_id = :pedido
                        order by posicao
                        """)
                .param("estabelecimento", estabelecimento.valor())
                .param("pedido", cabecalho.id())
                .query((resultado, linha) -> new PedidoItem(
                        new ItemId(Colunas.uuid(resultado, "item_id")),
                        resultado.getBigDecimal("quantidade"),
                        resultado.getBigDecimal("preco_unitario"),
                        OrigemPreco.valueOf(resultado.getString("origem"))))
                .list();
        return new Pedido(new PedidoId(cabecalho.id()), new CotacaoId(cabecalho.cotacao()),
                new FornecedorId(cabecalho.fornecedor()), cabecalho.data(), cabecalho.status(), itens);
    }
}
