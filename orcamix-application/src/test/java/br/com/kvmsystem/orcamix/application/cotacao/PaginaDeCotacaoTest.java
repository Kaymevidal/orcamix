package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.application.cotacao.CotacaoParaResponder.ItemParaCotar;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.naoTem;
import static br.com.kvmsystem.orcamix.application.teste.Cenario.preco;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** A página que o fornecedor abre pelo link, sem login. Atacado: tok1; hortifruti: tok2. */
class PaginaDeCotacaoTest {

    private final Cenario c = new Cenario().comCatalogo();
    private CotacaoId cotacao;

    @BeforeEach
    void rodadaEnviada() {
        cotacao = c.rodadaEnviada(Map.of(c.arroz, "13", c.tomate, "7.7"));
    }

    @Test
    void fornecedorVeSoOsItensDele() {
        CotacaoParaResponder pagina = c.paginaDeCotacao.abrir("tok2");

        assertThat(pagina.nomeFornecedor()).isEqualTo("Hortifruti Silva");
        assertThat(pagina.prazoLimite()).isEqualTo(Cenario.PRAZO);
        assertThat(pagina.itens()).extracting(ItemParaCotar::descricao).containsExactly("Tomate");
    }

    @Test
    void respostaAparecePreenchidaAoAbrirDeNovo() {
        c.paginaDeCotacao.responder("tok1", List.of(
                new PrecoInformado(c.arroz, dec("5.00"), false, "saco de 5 kg"), naoTem(c.tomate)));

        assertThat(c.paginaDeCotacao.abrir("tok1").itens())
                .extracting(ItemParaCotar::descricao, ItemParaCotar::situacao, ItemParaCotar::precoUnitario,
                        ItemParaCotar::observacao)
                .containsExactly(
                        tuple("Arroz agulhinha", SituacaoOferta.COTADA, dec("5.00"), "saco de 5 kg"),
                        tuple("Tomate", SituacaoOferta.INDISPONIVEL, null, null));
    }

    @Test
    void itemEmBrancoFicaSemResposta() {
        c.paginaDeCotacao.responder("tok1", List.of(
                preco(c.arroz, "5.00"), new PrecoInformado(c.tomate, null, false, null)));

        assertThat(c.paginaDeCotacao.abrir("tok1").itens()).extracting(ItemParaCotar::situacao)
                .containsExactly(SituacaoOferta.COTADA, SituacaoOferta.SEM_RESPOSTA);
        assertThat(c.painel.montar(c.restaurante, cotacao).fornecedoresQueResponderam()).isEqualTo(1);
    }

    @Test
    void naoTenhoValeMaisQueOPreco() {
        c.paginaDeCotacao.responder("tok2", List.of(new PrecoInformado(c.tomate, dec("50"), true, null)));

        assertThat(c.paginaDeCotacao.abrir("tok2").itens().getFirst().situacao())
                .isEqualTo(SituacaoOferta.INDISPONIVEL);
    }

    @ParameterizedTest(name = "preço {0} é recusado")
    @ValueSource(strings = {"0", "0.00", "-1"})
    void precoZeradoOuNegativo(String valor) {
        falhaCom(Erro.PRECO_INVALIDO, () -> c.paginaDeCotacao.responder("tok2", List.of(preco(c.tomate, valor))));
    }

    @Test
    void naoRespondeItemDeOutroFornecedor() {
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.paginaDeCotacao.responder("tok2", List.of(preco(c.arroz, "5"))));
    }

    @ParameterizedTest(name = "token \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"tok999", "   "})
    void linkInvalido(String token) {
        falhaCom(Erro.LINK_INVALIDO, () -> c.paginaDeCotacao.abrir(token));
        falhaCom(Erro.LINK_INVALIDO, () -> c.paginaDeCotacao.responder(token, List.of()));
    }

    @Test
    void linkExpiraNoPrazo() {
        c.relogio.avancar(Duration.between(Cenario.DOMINGO, Cenario.PRAZO).plusSeconds(1));

        // nem os itens nem o que ele respondeu: link encaminhado não continua abrindo
        falhaCom(Erro.PRAZO_ENCERRADO, () -> c.paginaDeCotacao.abrir("tok2"));
        falhaCom(Erro.PRAZO_ENCERRADO, () -> c.paginaDeCotacao.responder("tok2", List.of(preco(c.tomate, "50"))));
    }

    @Test
    void linkEncerraQuandoACotacaoViraPedido() {
        c.paginaDeCotacao.responder("tok2", List.of(preco(c.tomate, "50")));
        c.fechamento.gerarPedidos(c.restaurante, cotacao);

        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeCotacao.abrir("tok2"));
        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeCotacao.responder("tok2", List.of(preco(c.tomate, "40"))));
    }
}
