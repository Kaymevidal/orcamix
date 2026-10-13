package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.application.contagem.ListaParaContar.ItemParaContar;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** A página que o funcionário abre pelo link, sem login. A lista da Maria é o tok1. */
class PaginaDeContagemTest {

    private final Cenario c = new Cenario().comCatalogo();
    private ContagemId contagem;
    private ListaDeContagemId lista;

    @BeforeEach
    void listaDaMaria() {
        contagem = c.contagem.abrir(c.restaurante, "João");
        lista = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.sal, c.tomate, c.arroz)).lista();
    }

    @Test
    void itensNaOrdemDoEstoquePorLocalEDepoisPorNome() {
        ListaParaContar pagina = c.paginaDeContagem.abrir("tok1");

        assertThat(pagina.nomeEstabelecimento()).isEqualTo("Restaurante do João");
        assertThat(pagina.nomeFuncionario()).isEqualTo("Maria");
        assertThat(pagina.podeEnviar()).isTrue();
        assertThat(pagina.itens()).extracting(ItemParaContar::localEstoque, ItemParaContar::descricao)
                .containsExactly(
                        tuple("Câmara fria", "Tomate"),
                        tuple("Despensa", "Arroz agulhinha"),
                        tuple("Despensa", "Sal"));
    }

    @Test
    void depoisDoEnvioOLinkFechaENaoMostraMaisNada() {
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13"), c.tomate, dec("7.7")));

        ListaParaContar pagina = c.paginaDeContagem.abrir("tok1");

        assertThat(pagina.podeEnviar()).isFalse();
        assertThat(pagina.itens()).isEmpty();
        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("31"))));
        assertThat(c.listas.listas(c.restaurante, contagem).getFirst().status()).isEqualTo(StatusListaDeContagem.RECEBIDA);
    }

    @Test
    void recontagemChegaPorUmLinkNovoEOAntigoDeixaDeValer() {
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("130")));

        ListaParaRevisar recontagem = c.listas.pedirRecontagem(c.restaurante, contagem, lista);

        assertThat(recontagem.linkWhatsapp().toString()).contains("orcamix.teste%2Fl%2Ftok2");
        falhaCom(Erro.LINK_INVALIDO, () -> c.paginaDeContagem.abrir("tok1"));
        assertThat(c.paginaDeContagem.abrir("tok2").itens()).hasSize(3);
        c.paginaDeContagem.enviar("tok2", Map.of(c.arroz, dec("13")));
        assertThat(c.listas.listas(c.restaurante, contagem).getFirst().itens())
                .filteredOn(linha -> linha.quantidadeInformada() != null)
                .extracting(ListaParaRevisar.Linha::quantidadeInformada)
                .containsExactly(dec("13"));
    }

    @Test
    void campoEmBrancoChegaComoNuloEFicaSemContagem() {
        Map<ItemId, BigDecimal> formulario = new HashMap<>();
        formulario.put(c.arroz, dec("13"));
        formulario.put(c.sal, null);

        c.paginaDeContagem.enviar("tok1", formulario);

        assertThat(c.listas.listas(c.restaurante, contagem).getFirst().itens())
                .filteredOn(linha -> linha.quantidadeInformada() != null)
                .extracting(linha -> linha.item().descricao())
                .containsExactly("Arroz agulhinha");
    }

    @Test
    void quantidadeNegativaERecusada() {
        falhaCom(Erro.QUANTIDADE_INVALIDA, () -> c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("-1"))));
    }

    @Test
    void itemForaDaListaERecusado() {
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.paginaDeContagem.enviar("tok1", Map.of(c.feijao, dec("1"))));
    }

    @ParameterizedTest(name = "token \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"tok999"})
    void linkInvalido(String token) {
        falhaCom(Erro.LINK_INVALIDO, () -> c.paginaDeContagem.abrir(token));
        falhaCom(Erro.LINK_INVALIDO, () -> c.paginaDeContagem.enviar(token, Map.of()));
    }

    @Test
    void depoisDeAceitaOLinkEncerra() {
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));
        c.listas.aceitar(c.restaurante, contagem, lista);

        assertThat(c.paginaDeContagem.abrir("tok1").podeEnviar()).isFalse();
        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("31"))));
    }

    @Test
    void contagemFechadaEncerraOLink() {
        c.contagem.fechar(c.restaurante, contagem);

        assertThat(c.paginaDeContagem.abrir("tok1").podeEnviar()).isFalse();
        falhaCom(Erro.LINK_ENCERRADO, () -> c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13"))));
    }
}
