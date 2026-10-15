package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoItem;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;
import br.com.kvmsystem.orcamix.persistence.teste.PostgresDeTeste;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * O que o banco garante sozinho, por baixo do código: se um caso de uso errar,
 * o dado errado não chega a ser gravado. Os testes tentam gravar o errado de
 * propósito.
 */
class EsquemaDoBancoTest {

    private final Cenario c = new Cenario().comCatalogo();
    private final JdbcClient jdbc = JdbcClient.create(PostgresDeTeste.dataSource());

    @ParameterizedTest(name = "{0} nunca é apagado")
    @ValueSource(strings = {"item", "fornecedor", "funcionario"})
    void cadastroNuncaEApagado(String tabela) {
        assertThatThrownBy(() -> jdbc.sql("delete from " + tabela).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("apagado");

        assertThat(jdbc.sql("select count(*) from " + tabela).query(Long.class).single()).isPositive();
    }

    @Test
    void referenciaParaDadoDeOutroRestauranteERecusadaPeloBanco() {
        EstabelecimentoId ana = c.outroRestaurante();
        FornecedorId fornecedorDaAna = c.cadastroDeFornecedores.cadastrar(ana, "Empório", "(11) 3333-4444", null, null);

        // o caso de uso já barra com ITEM_NAO_ENCONTRADO; aqui é o banco que recusa
        assertThatThrownBy(() -> c.banco.catalogo.save(ana, new FornecedorItem(fornecedorDaAna, c.arroz, null, dec("1"))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(c.banco.catalogo.findAll(ana)).isEmpty();
    }

    @Test
    void restauranteNaoGravaPorCimaDaLinhaDeOutro() {
        EstabelecimentoId ana = c.outroRestaurante();
        Item arrozDoJoao = c.banco.itens.findById(c.restaurante, c.arroz).orElseThrow();

        assertThatThrownBy(() -> c.banco.itens.save(ana, arrozDoJoao))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("outro restaurante");

        assertThat(c.banco.itens.findById(ana, c.arroz)).isEmpty();
        assertThat(c.banco.itens.findById(c.restaurante, c.arroz)).isPresent();
    }

    @Test
    void emailDoLoginEUnicoNoSistemaInteiro() {
        EstabelecimentoId ana = c.outroRestaurante();

        assertThatThrownBy(() -> c.banco.usuarios.save(
                Usuario.novo(ana, "Outra", "joao@restaurante.com.br", "hash")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void umaContagemAbertaPorRestaurante() {
        c.contagem.abrir(c.restaurante, "João");

        assertThatThrownBy(() -> c.banco.contagens.save(c.restaurante,
                Contagem.abrir(LocalDate.of(2026, 10, 12), "Outro")))
                .isInstanceOf(DuplicateKeyException.class);

        EstabelecimentoId ana = c.outroRestaurante();
        assertThatCode(() -> c.banco.contagens.save(ana, Contagem.abrir(LocalDate.of(2026, 10, 12), "Ana")))
                .doesNotThrowAnyException();
    }

    @Test
    void umaCotacaoEmAndamentoPorRestaurante() {
        c.rodadaEnviada(Map.of(c.arroz, "13"));
        ContagemId outraContagem = c.contagemFechada(Map.of(c.tomate, "7.7"));
        Cotacao outra = new Cotacao(CotacaoId.novo(), outraContagem, Cenario.DOMINGO, Cenario.PRAZO,
                StatusCotacao.RASCUNHO,
                List.of(new CotacaoFornecedor(c.hortifruti, null, null,
                        List.of(new CotacaoItem(c.tomate, dec("8"), SituacaoOferta.SEM_RESPOSTA, null, null)))),
                Map.of());

        assertThatThrownBy(() -> c.banco.cotacoes.save(c.restaurante, outra))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void cotacaoCanceladaNaoContaComoEmAndamentoEOPrazoProrrogadoFicaGravado() {
        CotacaoId primeira = c.rodadaEnviada(Map.of(c.arroz, "13"));
        c.rodada.prorrogar(c.restaurante, primeira, Cenario.PRAZO.plusSeconds(86_400));
        assertThat(c.banco.cotacoes.findById(c.restaurante, primeira).orElseThrow().prazoLimite())
                .isEqualTo(Cenario.PRAZO.plusSeconds(86_400));

        c.rodada.cancelar(c.restaurante, primeira);
        ContagemId outraContagem = c.contagemFechada(Map.of(c.tomate, "7.7"));
        Cotacao outra = new Cotacao(CotacaoId.novo(), outraContagem, Cenario.DOMINGO, Cenario.PRAZO,
                StatusCotacao.RASCUNHO,
                List.of(new CotacaoFornecedor(c.hortifruti, null, null,
                        List.of(new CotacaoItem(c.tomate, dec("8"), SituacaoOferta.SEM_RESPOSTA, null, null)))),
                Map.of());

        c.banco.cotacoes.save(c.restaurante, outra);

        assertThat(c.banco.cotacoes.findById(c.restaurante, primeira).orElseThrow().status())
                .isEqualTo(StatusCotacao.CANCELADA);
        assertThat(c.banco.cotacoes.findEmAndamento(c.restaurante)).map(Cotacao::id).contains(outra.id());
    }

    @Test
    void tokenDeLinkEUnicoNoSistemaInteiro() {
        EstabelecimentoId ana = c.outroRestaurante();
        ItemId azeite = c.cadastroDeItens.cadastrar(ana, "Azeite", Unidade.L, null, null, dec("2"));
        FuncionarioId joana = c.cadastroDeFuncionarios.cadastrar(ana, "Joana", "(11) 97777-6666");

        Contagem doJoao = Contagem.abrir(LocalDate.of(2026, 10, 11), "João");
        doJoao.enviarLista(c.maria, List.of(c.arroz), "token-repetido");
        c.banco.contagens.save(c.restaurante, doJoao);

        Contagem daAna = Contagem.abrir(LocalDate.of(2026, 10, 11), "Ana");
        daAna.enviarLista(joana, List.of(azeite), "token-repetido");

        assertThatThrownBy(() -> c.banco.contagens.save(ana, daAna)).isInstanceOf(DuplicateKeyException.class);
        assertThat(c.banco.contagens.findByTokenDeLista("token-repetido"))
                .hasValueSatisfying(achada -> assertThat(achada.estabelecimento()).isEqualTo(c.restaurante));
    }

    @Test
    void itemNaoFicaEmDuasListasDaMesmaContagem() {
        Contagem contagem = Contagem.abrir(LocalDate.of(2026, 10, 11), "João");
        contagem.enviarLista(c.maria, List.of(c.arroz), "tok-a");
        c.banco.contagens.save(c.restaurante, contagem);

        // o domínio impede; para provar o banco, grava a repetição direto
        UUID outraLista = UUID.randomUUID();
        jdbc.sql("""
                        insert into contagem_lista (estabelecimento_id, id, contagem_id, funcionario_id, token,
                                                    status, posicao)
                        values (:e, :lista, :contagem, :funcionario, 'tok-b', 'ENVIADA', 1)
                        """)
                .param("e", c.restaurante.valor())
                .param("lista", outraLista)
                .param("contagem", contagem.id().valor())
                .param("funcionario", c.pedro.valor())
                .update();

        assertThatThrownBy(() -> jdbc.sql("""
                        insert into contagem_lista_item (estabelecimento_id, contagem_id, lista_id, item_id, posicao)
                        values (:e, :contagem, :lista, :item, 0)
                        """)
                .param("e", c.restaurante.valor())
                .param("contagem", contagem.id().valor())
                .param("lista", outraLista)
                .param("item", c.arroz.valor())
                .update())
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void quantidadeNegativaEPrecoZeroSaoRecusados() {
        ContagemId contagem = c.contagem.abrir(c.restaurante, "João");

        assertThatThrownBy(() -> jdbc.sql("""
                        insert into contagem_quantidade (estabelecimento_id, contagem_id, item_id, posicao, quantidade)
                        values (:e, :contagem, :item, 0, -1)
                        """)
                .param("e", c.restaurante.valor())
                .param("contagem", contagem.valor())
                .param("item", c.arroz.valor())
                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.sql("""
                        insert into historico_preco (estabelecimento_id, item_id, fornecedor_id, preco, data)
                        values (:e, :item, :fornecedor, 0, current_date)
                        """)
                .param("e", c.restaurante.valor())
                .param("item", c.arroz.valor())
                .param("fornecedor", c.atacado.valor())
                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest(name = "trilha recusa: {0}")
    @ValueSource(strings = {
            "update atividade set detalhe = 'reescrito'",
            "update atividade set autor_nome = 'Outro' where tipo = 'ITEM_CADASTRADO'",
            "delete from atividade",
            "delete from atividade where tipo = 'FUNCIONARIO_CADASTRADO'"})
    void trilhaDeAuditoriaNaoEReescritaNemApagada(String sql) {
        List<String> antes = jdbc.sql("select detalhe from atividade order by ordem").query(String.class).list();
        assertThat(antes).hasSize(14);

        assertThatThrownBy(() -> jdbc.sql(sql).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("só aceita inclusão");

        assertThat(jdbc.sql("select detalhe from atividade order by ordem").query(String.class).list())
                .isEqualTo(antes);
    }

    @ParameterizedTest(name = "atividade recusada: autor_tipo={0}, detalhe com {1} caracteres")
    @CsvSource({
            "ADMIN, 10",
            "USUARIO, 501",
            "'', 10"})
    void atividadeForaDoFormatoERecusadaPeloBanco(String autorTipo, int tamanhoDoDetalhe) {
        assertThatThrownBy(() -> jdbc.sql("""
                        insert into atividade (id, estabelecimento_id, ocorrida_em, tipo, autor_tipo, autor_id,
                                               autor_nome, detalhe)
                        values (:id, :e, now(), 'ITEM_CADASTRADO', :autorTipo, :autor, 'João', :detalhe)
                        """)
                .param("id", UUID.randomUUID())
                .param("e", c.restaurante.valor())
                .param("autorTipo", autorTipo)
                .param("autor", UUID.randomUUID())
                .param("detalhe", "x".repeat(tamanhoDoDetalhe))
                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void atividadeNaoApontaParaRestauranteQueNaoExiste() {
        assertThatThrownBy(() -> jdbc.sql("""
                        insert into atividade (id, estabelecimento_id, ocorrida_em, tipo, autor_tipo, autor_id,
                                               autor_nome, detalhe)
                        values (:id, :e, now(), 'ITEM_CADASTRADO', 'USUARIO', :autor, 'João', 'Arroz')
                        """)
                .param("id", UUID.randomUUID())
                .param("e", UUID.randomUUID())
                .param("autor", UUID.randomUUID())
                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void numerosVoltamExatamenteComAEscalaQueForamGravados() {
        ItemId azeite = c.cadastroDeItens.cadastrar(c.restaurante, "Azeite", Unidade.L, null, null, dec("2.500"));
        c.cadastroDeFornecedores.vincularItem(c.restaurante, c.atacado, azeite, null, dec("0.5"));

        assertThat(c.banco.itens.findById(c.restaurante, azeite).orElseThrow().consumoSemanal())
                .isEqualTo(dec("2.500"));
        assertThat(c.banco.catalogo.findByFornecedor(c.restaurante, c.atacado))
                .filteredOn(vinculo -> vinculo.item().equals(azeite))
                .singleElement()
                .satisfies(vinculo -> assertThat(vinculo.embalagemMinima()).isEqualTo(dec("0.5")));
    }
}
