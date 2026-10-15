package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.NoEstabelecimento;
import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoItem;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A cotação inteira — fornecedores, itens, respostas e trocas do painel — lida
 * e gravada junto. A leitura trava a linha da cotação até o fim da transação:
 * dois fornecedores respondendo ao mesmo tempo se enfileiram, e o segundo lê a
 * resposta do primeiro antes de gravar a dele.
 */
public final class CotacaoRepositoryJdbc implements CotacaoRepository {

    private record Cabecalho(UUID estabelecimento, UUID id, UUID contagem, Instant dataAbertura,
                             Instant prazoLimite, StatusCotacao status) {
    }

    private record LinhaFornecedor(FornecedorId fornecedor, String token, Instant respondidaEm) {
    }

    private record LinhaItem(FornecedorId fornecedor, CotacaoItem item) {
    }

    private record Escolha(ItemId item, FornecedorId fornecedor) {
    }

    private static final String CABECALHO = """
            select c.estabelecimento_id, c.id, c.contagem_id, c.data_abertura, c.prazo_limite, c.status
            from cotacao c
            """;

    private final JdbcClient jdbc;
    private final TransactionOperations transacao;

    public CotacaoRepositoryJdbc(JdbcClient jdbc, TransactionOperations transacao) {
        this.jdbc = jdbc;
        this.transacao = transacao;
    }

    @Override
    public Optional<Cotacao> findById(EstabelecimentoId estabelecimento, CotacaoId id) {
        return jdbc.sql(CABECALHO + " where c.estabelecimento_id = :estabelecimento and c.id = :id for update")
                .param("estabelecimento", estabelecimento.valor())
                .param("id", id.valor())
                .query(CotacaoRepositoryJdbc::cabecalho)
                .optional()
                .map(this::montar);
    }

    @Override
    public Optional<Cotacao> findEmAndamento(EstabelecimentoId estabelecimento) {
        return jdbc.sql(CABECALHO + " where c.estabelecimento_id = :estabelecimento"
                        + " and c.status not in ('FECHADA', 'CANCELADA') for update")
                .param("estabelecimento", estabelecimento.valor())
                .query(CotacaoRepositoryJdbc::cabecalho)
                .optional()
                .map(this::montar);
    }

    @Override
    public Optional<Cotacao> findMaisRecente(EstabelecimentoId estabelecimento) {
        // só para leitura: sem for update
        return jdbc.sql(CABECALHO + " where c.estabelecimento_id = :estabelecimento order by c.ordem desc limit 1")
                .param("estabelecimento", estabelecimento.valor())
                .query(CotacaoRepositoryJdbc::cabecalho)
                .optional()
                .map(this::montar);
    }

    @Override
    public Optional<NoEstabelecimento<Cotacao>> findByToken(String token) {
        // a única leitura sem restaurante: o token é global, e devolve o dono junto
        return jdbc.sql(CABECALHO + """
                         join cotacao_fornecedor f
                           on f.estabelecimento_id = c.estabelecimento_id and f.cotacao_id = c.id
                        where f.token = :token
                        for update of c
                        """)
                .param("token", token)
                .query(CotacaoRepositoryJdbc::cabecalho)
                .optional()
                .map(cabecalho -> new NoEstabelecimento<>(
                        new EstabelecimentoId(cabecalho.estabelecimento()), montar(cabecalho)));
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, Cotacao cotacao) {
        transacao.executeWithoutResult(status -> {
            UUID restaurante = estabelecimento.valor();
            UUID id = cotacao.id().valor();

            // a contagem de origem e a abertura não mudam depois de montada, como no domínio; o prazo pode ser prorrogado
            int linhas = jdbc.sql("""
                            insert into cotacao (id, estabelecimento_id, contagem_id, data_abertura,
                                                 prazo_limite, status)
                            values (:id, :estabelecimento, :contagem, :dataAbertura, :prazoLimite, :status)
                            on conflict (id) do update set status = excluded.status,
                                                           prazo_limite = excluded.prazo_limite
                            where cotacao.estabelecimento_id = excluded.estabelecimento_id
                            """)
                    .param("id", id)
                    .param("estabelecimento", restaurante)
                    .param("contagem", cotacao.contagem().valor())
                    .param("dataAbertura", Colunas.paraBanco(cotacao.dataAbertura()))
                    .param("prazoLimite", Colunas.paraBanco(cotacao.prazoLimite()))
                    .param("status", cotacao.status().name())
                    .update();
            Colunas.exigirDono(linhas, "cotacao", cotacao.id());

            // o que é filho da cotação é regravado inteiro, do mais dependente para o menos
            for (String tabela : List.of("cotacao_escolha_manual", "cotacao_item", "cotacao_fornecedor")) {
                jdbc.sql("delete from " + tabela + " where estabelecimento_id = :estabelecimento"
                                + " and cotacao_id = :cotacao")
                        .param("estabelecimento", restaurante)
                        .param("cotacao", id)
                        .update();
            }

            int posicaoDoFornecedor = 0;
            for (CotacaoFornecedor parte : cotacao.fornecedores()) {
                jdbc.sql("""
                                insert into cotacao_fornecedor (estabelecimento_id, cotacao_id, fornecedor_id,
                                                                token, respondida_em, posicao)
                                values (:estabelecimento, :cotacao, :fornecedor, :token, :respondidaEm, :posicao)
                                """)
                        .param("estabelecimento", restaurante)
                        .param("cotacao", id)
                        .param("fornecedor", parte.fornecedor().valor())
                        .param("token", parte.token().orElse(null), Types.VARCHAR)
                        .param("respondidaEm", Colunas.paraBanco(parte.respondidaEm().orElse(null)),
                                Types.TIMESTAMP_WITH_TIMEZONE)
                        .param("posicao", posicaoDoFornecedor++)
                        .update();

                int posicaoDoItem = 0;
                for (CotacaoItem item : parte.itens()) {
                    jdbc.sql("""
                                    insert into cotacao_item (estabelecimento_id, cotacao_id, fornecedor_id,
                                                              item_id, posicao, quantidade_solicitada, situacao,
                                                              preco_unitario, observacao)
                                    values (:estabelecimento, :cotacao, :fornecedor, :item, :posicao,
                                            :quantidade, :situacao, :preco, :observacao)
                                    """)
                            .param("estabelecimento", restaurante)
                            .param("cotacao", id)
                            .param("fornecedor", parte.fornecedor().valor())
                            .param("item", item.item().valor())
                            .param("posicao", posicaoDoItem++)
                            .param("quantidade", item.quantidadeSolicitada())
                            .param("situacao", item.situacao().name())
                            .param("preco", item.precoUnitario(), Types.NUMERIC)
                            .param("observacao", item.observacao(), Types.VARCHAR)
                            .update();
                }
            }

            int posicaoDaEscolha = 0;
            for (Map.Entry<ItemId, FornecedorId> escolha : cotacao.escolhasManuais().entrySet()) {
                jdbc.sql("""
                                insert into cotacao_escolha_manual (estabelecimento_id, cotacao_id, item_id,
                                                                    fornecedor_id, posicao)
                                values (:estabelecimento, :cotacao, :item, :fornecedor, :posicao)
                                """)
                        .param("estabelecimento", restaurante)
                        .param("cotacao", id)
                        .param("item", escolha.getKey().valor())
                        .param("fornecedor", escolha.getValue().valor())
                        .param("posicao", posicaoDaEscolha++)
                        .update();
            }
        });
    }

    private static Cabecalho cabecalho(ResultSet resultado, int linha) throws SQLException {
        return new Cabecalho(
                Colunas.uuid(resultado, "estabelecimento_id"),
                Colunas.uuid(resultado, "id"),
                Colunas.uuid(resultado, "contagem_id"),
                Colunas.instante(resultado, "data_abertura"),
                Colunas.instante(resultado, "prazo_limite"),
                StatusCotacao.valueOf(resultado.getString("status")));
    }

    private Cotacao montar(Cabecalho cabecalho) {
        List<LinhaFornecedor> linhasDosFornecedores = jdbc.sql("""
                        select fornecedor_id, token, respondida_em from cotacao_fornecedor
                        where estabelecimento_id = :estabelecimento and cotacao_id = :cotacao
                        order by posicao
                        """)
                .param("estabelecimento", cabecalho.estabelecimento())
                .param("cotacao", cabecalho.id())
                .query((resultado, linha) -> new LinhaFornecedor(
                        new FornecedorId(Colunas.uuid(resultado, "fornecedor_id")),
                        resultado.getString("token"),
                        Colunas.instante(resultado, "respondida_em")))
                .list();

        List<LinhaItem> linhasDosItens = jdbc.sql("""
                        select fornecedor_id, item_id, quantidade_solicitada, situacao, preco_unitario, observacao
                        from cotacao_item
                        where estabelecimento_id = :estabelecimento and cotacao_id = :cotacao
                        order by fornecedor_id, posicao
                        """)
                .param("estabelecimento", cabecalho.estabelecimento())
                .param("cotacao", cabecalho.id())
                .query((resultado, linha) -> new LinhaItem(
                        new FornecedorId(Colunas.uuid(resultado, "fornecedor_id")),
                        new CotacaoItem(
                                new ItemId(Colunas.uuid(resultado, "item_id")),
                                resultado.getBigDecimal("quantidade_solicitada"),
                                SituacaoOferta.valueOf(resultado.getString("situacao")),
                                resultado.getBigDecimal("preco_unitario"),
                                resultado.getString("observacao"))))
                .list();

        Map<FornecedorId, List<CotacaoItem>> itensDoFornecedor = new HashMap<>();
        for (LinhaItem linha : linhasDosItens) {
            itensDoFornecedor.computeIfAbsent(linha.fornecedor(), fornecedor -> new ArrayList<>()).add(linha.item());
        }
        List<CotacaoFornecedor> partes = linhasDosFornecedores.stream()
                .map(parte -> new CotacaoFornecedor(parte.fornecedor(), parte.token(), parte.respondidaEm(),
                        itensDoFornecedor.getOrDefault(parte.fornecedor(), List.of())))
                .toList();

        Map<ItemId, FornecedorId> escolhasManuais = new LinkedHashMap<>();
        jdbc.sql("""
                        select item_id, fornecedor_id from cotacao_escolha_manual
                        where estabelecimento_id = :estabelecimento and cotacao_id = :cotacao
                        order by posicao
                        """)
                .param("estabelecimento", cabecalho.estabelecimento())
                .param("cotacao", cabecalho.id())
                .query((resultado, linha) -> new Escolha(
                        new ItemId(Colunas.uuid(resultado, "item_id")),
                        new FornecedorId(Colunas.uuid(resultado, "fornecedor_id"))))
                .list()
                .forEach(escolha -> escolhasManuais.put(escolha.item(), escolha.fornecedor()));

        return new Cotacao(new CotacaoId(cabecalho.id()), new ContagemId(cabecalho.contagem()),
                cabecalho.dataAbertura(), cabecalho.prazoLimite(), cabecalho.status(), partes, escolhasManuais);
    }
}
