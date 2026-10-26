package br.com.kvmsystem.orcamix.persistence.teste;

import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.application.teste.Banco;
import br.com.kvmsystem.orcamix.application.teste.FabricaDeBanco;
import br.com.kvmsystem.orcamix.application.teste.HistoricoParaConferir;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.persistence.PersistenciaJdbc;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Registrada em {@code META-INF/services}: com ela no classpath, o
 * {@code Cenario} dos testes de orcamix-application usa o PostgreSQL de verdade
 * em vez da memória. Cada {@code new Cenario()} começa de um banco vazio.
 */
public final class FabricaDeBancoPostgres implements FabricaDeBanco {

    @Override
    public Banco novo() {
        PostgresDeTeste.limpar();
        PersistenciaJdbc persistencia = PersistenciaJdbc.sobre(PostgresDeTeste.dataSource());
        JdbcClient jdbc = JdbcClient.create(PostgresDeTeste.dataSource());
        return new Banco(persistencia.estabelecimentos(), persistencia.usuarios(), persistencia.itens(),
                persistencia.fornecedores(), persistencia.funcionarios(), persistencia.catalogo(),
                persistencia.contagens(), persistencia.cotacoes(), persistencia.pedidos(),
                new HistoricoNoBanco(persistencia.historico(), jdbc), persistencia.atividades(),
                persistencia.assinaturas(), persistencia.transacao());
    }

    /** O histórico de verdade, mais a leitura "tudo do restaurante" que só o teste usa. */
    private record HistoricoNoBanco(HistoricoPrecoRepository real, JdbcClient jdbc)
            implements HistoricoParaConferir {

        @Override
        public Optional<BigDecimal> findUltimoPreco(EstabelecimentoId estabelecimento, ItemId item,
                                                    FornecedorId fornecedor) {
            return real.findUltimoPreco(estabelecimento, item, fornecedor);
        }

        @Override
        public Map<ItemId, BigDecimal> findUltimosPrecos(EstabelecimentoId estabelecimento) {
            return real.findUltimosPrecos(estabelecimento);
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, HistoricoPreco preco) {
            real.save(estabelecimento, preco);
        }

        @Override
        public List<HistoricoPreco> todos(EstabelecimentoId estabelecimento) {
            return jdbc.sql("""
                            select item_id, fornecedor_id, preco, data from historico_preco
                            where estabelecimento_id = :estabelecimento order by ordem
                            """)
                    .param("estabelecimento", estabelecimento.valor())
                    .query((resultado, linha) -> new HistoricoPreco(
                            new ItemId(resultado.getObject("item_id", java.util.UUID.class)),
                            new FornecedorId(resultado.getObject("fornecedor_id", java.util.UUID.class)),
                            resultado.getBigDecimal("preco"),
                            resultado.getObject("data", java.time.LocalDate.class)))
                    .list();
        }
    }
}
