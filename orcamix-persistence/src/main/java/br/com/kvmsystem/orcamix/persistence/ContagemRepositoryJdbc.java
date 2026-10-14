package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.NoEstabelecimento;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusContagem;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A contagem inteira — quantidades, listas e itens das listas — lida e gravada
 * junto. A leitura trava a linha da contagem até o fim da transação: dois
 * funcionários enviando ao mesmo tempo se enfileiram em vez de um apagar a
 * lista do outro.
 */
public final class ContagemRepositoryJdbc implements ContagemRepository {

    private record Cabecalho(UUID estabelecimento, UUID id, LocalDate data, String responsavel,
                             StatusContagem status) {
    }

    private record QuantidadeContada(ItemId item, BigDecimal quantidade) {
    }

    private record LinhaLista(UUID id, FuncionarioId funcionario, String token, StatusListaDeContagem status,
                              Instant recebidaEm) {
    }

    private record LinhaItem(UUID lista, ItemId item, BigDecimal informada) {
    }

    private static final String CABECALHO = """
            select c.estabelecimento_id, c.id, c.data, c.responsavel, c.status
            from contagem c
            """;

    private final JdbcClient jdbc;
    private final TransactionOperations transacao;

    public ContagemRepositoryJdbc(JdbcClient jdbc, TransactionOperations transacao) {
        this.jdbc = jdbc;
        this.transacao = transacao;
    }

    @Override
    public Optional<Contagem> findById(EstabelecimentoId estabelecimento, ContagemId id) {
        return jdbc.sql(CABECALHO + " where c.estabelecimento_id = :estabelecimento and c.id = :id for update")
                .param("estabelecimento", estabelecimento.valor())
                .param("id", id.valor())
                .query(ContagemRepositoryJdbc::cabecalho)
                .optional()
                .map(this::montar);
    }

    @Override
    public Optional<Contagem> findAberta(EstabelecimentoId estabelecimento) {
        return jdbc.sql(CABECALHO + " where c.estabelecimento_id = :estabelecimento and c.status = 'ABERTA'"
                        + " for update")
                .param("estabelecimento", estabelecimento.valor())
                .query(ContagemRepositoryJdbc::cabecalho)
                .optional()
                .map(this::montar);
    }

    @Override
    public Optional<Contagem> findMaisRecente(EstabelecimentoId estabelecimento) {
        // só para leitura: sem for update
        return jdbc.sql(CABECALHO + " where c.estabelecimento_id = :estabelecimento order by c.ordem desc limit 1")
                .param("estabelecimento", estabelecimento.valor())
                .query(ContagemRepositoryJdbc::cabecalho)
                .optional()
                .map(this::montar);
    }

    @Override
    public Optional<NoEstabelecimento<Contagem>> findByTokenDeLista(String token) {
        // a única leitura sem restaurante: o token é global, e devolve o dono junto
        return jdbc.sql(CABECALHO + """
                         join contagem_lista l
                           on l.estabelecimento_id = c.estabelecimento_id and l.contagem_id = c.id
                        where l.token = :token
                        for update of c
                        """)
                .param("token", token)
                .query(ContagemRepositoryJdbc::cabecalho)
                .optional()
                .map(cabecalho -> new NoEstabelecimento<>(
                        new EstabelecimentoId(cabecalho.estabelecimento()), montar(cabecalho)));
    }

    @Override
    public void save(EstabelecimentoId estabelecimento, Contagem contagem) {
        transacao.executeWithoutResult(status -> {
            UUID restaurante = estabelecimento.valor();
            UUID id = contagem.id().valor();

            // a data e o responsável não mudam depois de aberta, como no domínio
            int linhas = jdbc.sql("""
                            insert into contagem (id, estabelecimento_id, data, responsavel, status)
                            values (:id, :estabelecimento, :data, :responsavel, :status)
                            on conflict (id) do update set status = excluded.status
                            where contagem.estabelecimento_id = excluded.estabelecimento_id
                            """)
                    .param("id", id)
                    .param("estabelecimento", restaurante)
                    .param("data", contagem.data())
                    .param("responsavel", contagem.responsavel(), Types.VARCHAR)
                    .param("status", contagem.status().name())
                    .update();
            Colunas.exigirDono(linhas, "contagem", contagem.id());

            // o que é filho da contagem é regravado inteiro, do mais dependente para o menos
            for (String tabela : List.of("contagem_lista_item", "contagem_lista", "contagem_quantidade")) {
                jdbc.sql("delete from " + tabela + " where estabelecimento_id = :estabelecimento"
                                + " and contagem_id = :contagem")
                        .param("estabelecimento", restaurante)
                        .param("contagem", id)
                        .update();
            }

            int posicao = 0;
            for (Map.Entry<ItemId, BigDecimal> contada : contagem.estoqueContado().entrySet()) {
                jdbc.sql("""
                                insert into contagem_quantidade
                                    (estabelecimento_id, contagem_id, item_id, posicao, quantidade)
                                values (:estabelecimento, :contagem, :item, :posicao, :quantidade)
                                """)
                        .param("estabelecimento", restaurante)
                        .param("contagem", id)
                        .param("item", contada.getKey().valor())
                        .param("posicao", posicao++)
                        .param("quantidade", contada.getValue())
                        .update();
            }

            int posicaoDaLista = 0;
            for (ListaDeContagem lista : contagem.listas()) {
                jdbc.sql("""
                                insert into contagem_lista (estabelecimento_id, id, contagem_id, funcionario_id,
                                                            token, status, recebida_em, posicao)
                                values (:estabelecimento, :id, :contagem, :funcionario,
                                        :token, :status, :recebidaEm, :posicao)
                                """)
                        .param("estabelecimento", restaurante)
                        .param("id", lista.id().valor())
                        .param("contagem", id)
                        .param("funcionario", lista.funcionario().valor())
                        .param("token", lista.token())
                        .param("status", lista.status().name())
                        .param("recebidaEm", Colunas.paraBanco(lista.recebidaEm().orElse(null)),
                                Types.TIMESTAMP_WITH_TIMEZONE)
                        .param("posicao", posicaoDaLista++)
                        .update();

                Map<ItemId, BigDecimal> informadas = lista.quantidadesInformadas();
                int posicaoDoItem = 0;
                for (ItemId item : lista.itens()) {
                    jdbc.sql("""
                                    insert into contagem_lista_item (estabelecimento_id, contagem_id, lista_id,
                                                                     item_id, posicao, quantidade_informada)
                                    values (:estabelecimento, :contagem, :lista, :item, :posicao, :informada)
                                    """)
                            .param("estabelecimento", restaurante)
                            .param("contagem", id)
                            .param("lista", lista.id().valor())
                            .param("item", item.valor())
                            .param("posicao", posicaoDoItem++)
                            .param("informada", informadas.get(item), Types.NUMERIC)
                            .update();
                }
            }
        });
    }

    private static Cabecalho cabecalho(java.sql.ResultSet resultado, int linha) throws java.sql.SQLException {
        return new Cabecalho(
                Colunas.uuid(resultado, "estabelecimento_id"),
                Colunas.uuid(resultado, "id"),
                Colunas.data(resultado, "data"),
                resultado.getString("responsavel"),
                StatusContagem.valueOf(resultado.getString("status")));
    }

    private Contagem montar(Cabecalho cabecalho) {
        Map<ItemId, BigDecimal> quantidades = new LinkedHashMap<>();
        jdbc.sql("""
                        select item_id, quantidade from contagem_quantidade
                        where estabelecimento_id = :estabelecimento and contagem_id = :contagem
                        order by posicao
                        """)
                .param("estabelecimento", cabecalho.estabelecimento())
                .param("contagem", cabecalho.id())
                .query((resultado, linha) -> new QuantidadeContada(
                        new ItemId(Colunas.uuid(resultado, "item_id")), resultado.getBigDecimal("quantidade")))
                .list()
                .forEach(contada -> quantidades.put(contada.item(), contada.quantidade()));

        List<LinhaLista> linhasDasListas = jdbc.sql("""
                        select id, funcionario_id, token, status, recebida_em from contagem_lista
                        where estabelecimento_id = :estabelecimento and contagem_id = :contagem
                        order by posicao
                        """)
                .param("estabelecimento", cabecalho.estabelecimento())
                .param("contagem", cabecalho.id())
                .query((resultado, linha) -> new LinhaLista(
                        Colunas.uuid(resultado, "id"),
                        new FuncionarioId(Colunas.uuid(resultado, "funcionario_id")),
                        resultado.getString("token"),
                        StatusListaDeContagem.valueOf(resultado.getString("status")),
                        Colunas.instante(resultado, "recebida_em")))
                .list();

        List<LinhaItem> linhasDosItens = jdbc.sql("""
                        select lista_id, item_id, quantidade_informada from contagem_lista_item
                        where estabelecimento_id = :estabelecimento and contagem_id = :contagem
                        order by lista_id, posicao
                        """)
                .param("estabelecimento", cabecalho.estabelecimento())
                .param("contagem", cabecalho.id())
                .query((resultado, linha) -> new LinhaItem(
                        Colunas.uuid(resultado, "lista_id"),
                        new ItemId(Colunas.uuid(resultado, "item_id")),
                        resultado.getBigDecimal("quantidade_informada")))
                .list();

        Map<UUID, List<ItemId>> itensDaLista = new HashMap<>();
        Map<UUID, Map<ItemId, BigDecimal>> informadasDaLista = new HashMap<>();
        for (LinhaItem item : linhasDosItens) {
            itensDaLista.computeIfAbsent(item.lista(), lista -> new ArrayList<>()).add(item.item());
            if (item.informada() != null) {
                informadasDaLista.computeIfAbsent(item.lista(), lista -> new LinkedHashMap<>())
                        .put(item.item(), item.informada());
            }
        }

        List<ListaDeContagem> listas = linhasDasListas.stream()
                .map(lista -> new ListaDeContagem(
                        new ListaDeContagemId(lista.id()), lista.funcionario(), lista.token(),
                        itensDaLista.getOrDefault(lista.id(), List.of()), lista.status(),
                        informadasDaLista.getOrDefault(lista.id(), Map.of()), lista.recebidaEm()))
                .toList();

        return new Contagem(new ContagemId(cabecalho.id()), cabecalho.data(), cabecalho.responsavel(),
                cabecalho.status(), quantidades, listas);
    }
}
