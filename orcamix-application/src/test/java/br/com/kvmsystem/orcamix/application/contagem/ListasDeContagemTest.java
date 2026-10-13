package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/** O lado do João: manda as listas, revisa, aceita ou devolve. */
class ListasDeContagemTest {

    private final Cenario c = new Cenario().comCatalogo();
    private ContagemId contagem;

    @BeforeEach
    void abrirContagem() {
        contagem = c.contagem.abrir(c.restaurante, "João");
    }

    @Test
    void enviarListaDevolveOLinkDoWhatsappProntoParaOFuncionario() {
        ListaParaRevisar lista = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz, c.feijao));

        assertThat(lista.nomeFuncionario()).isEqualTo("Maria");
        assertThat(lista.status()).isEqualTo(StatusListaDeContagem.ENVIADA);
        String texto = URLDecoder.decode(lista.linkWhatsapp().getRawQuery().substring("text=".length()),
                StandardCharsets.UTF_8);
        assertThat(texto).isEqualTo("""
                Oi, Maria! Segue sua lista da contagem de estoque (2 itens):
                https://orcamix.teste/l/tok1
                É só abrir, contar e enviar. Obrigado!""");
    }

    @Test
    void itemSelecionadoDuasVezesContaUmaSo() {
        ListaParaRevisar lista = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz, c.arroz, c.feijao));

        assertThat(lista.itens()).hasSize(2);
    }

    @Test
    void cadaItemComUmFuncionarioSo() {
        c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz, c.feijao));

        assertThatFalhaComItens(() -> c.listas.enviarLista(c.restaurante, contagem, c.pedro, List.of(c.tomate, c.feijao)));
        assertThat(c.listas.listas(c.restaurante, contagem)).hasSize(1);
    }

    private static void assertThatFalhaComItens(ThrowingCallable operacao) {
        assertThatThrownBy(operacao)
                .isInstanceOfSatisfying(ErroDeAplicacao.class, erro -> {
                    assertThat(erro.erro()).isEqualTo(Erro.ITEM_EM_OUTRA_LISTA);
                    assertThat(erro.detalhe()).isEqualTo("Feijão carioca");
                });
    }

    @Test
    void validacoesDoEnvio() {
        falhaCom(Erro.LISTA_VAZIA, () -> c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of()));
        falhaCom(Erro.FUNCIONARIO_NAO_ENCONTRADO,
                () -> c.listas.enviarLista(c.restaurante, contagem, FuncionarioId.novo(), List.of(c.arroz)));
        falhaCom(Erro.ITEM_NAO_ENCONTRADO, () -> c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(ItemId.novo())));

        c.cadastroDeFuncionarios.desativar(c.restaurante, c.pedro);
        falhaCom(Erro.FUNCIONARIO_INATIVO, () -> c.listas.enviarLista(c.restaurante, contagem, c.pedro, List.of(c.arroz)));

        c.cadastroDeItens.desativar(c.restaurante, c.sal);
        falhaCom(Erro.ITEM_INATIVO, () -> c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.sal)));

        c.contagem.fechar(c.restaurante, contagem);
        falhaCom(Erro.CONTAGEM_FECHADA, () -> c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz)));
    }

    @Test
    void revisaoMostraOQueOFuncionarioInformou() {
        c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz, c.feijao));
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));

        ListaParaRevisar lista = c.listas.listas(c.restaurante, contagem).getFirst();

        assertThat(lista.status()).isEqualTo(StatusListaDeContagem.RECEBIDA);
        assertThat(lista.recebidaEm()).contains(Cenario.DOMINGO);
        assertThat(lista.itens()).extracting(linha -> linha.item().descricao(), ListaParaRevisar.Linha::quantidadeInformada)
                .containsExactly(
                        tuple("Arroz agulhinha", dec("13")),
                        tuple("Feijão carioca", null));
    }

    @Test
    void aceitarJogaAsQuantidadesNaContagem() {
        ListaDeContagemId lista = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz)).lista();
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));

        c.listas.aceitar(c.restaurante, contagem, lista);

        assertThat(c.contagem.necessidade(c.restaurante, contagem).aComprar())
                .singleElement()
                .satisfies(n -> assertThat(n.quantidade()).isEqualByComparingTo("7"));
    }

    @Test
    void soRevisaListaRecebida() {
        ListaDeContagemId lista = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz)).lista();

        falhaCom(Erro.LISTA_NAO_RECEBIDA, () -> c.listas.aceitar(c.restaurante, contagem, lista));
        falhaCom(Erro.LISTA_NAO_RECEBIDA, () -> c.listas.pedirRecontagem(c.restaurante, contagem, lista));
        falhaCom(Erro.LISTA_NAO_ENCONTRADA, () -> c.listas.aceitar(c.restaurante, contagem, ListaDeContagemId.novo()));

        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));
        c.listas.aceitar(c.restaurante, contagem, lista);
        falhaCom(Erro.LISTA_JA_ACEITA, () -> c.listas.aceitar(c.restaurante, contagem, lista));
    }

    @Test
    void naoFechaComListaEsperandoRevisao() {
        ListaDeContagemId daMaria = c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz)).lista();
        c.listas.enviarLista(c.restaurante, contagem, c.pedro, List.of(c.tomate));
        c.paginaDeContagem.enviar("tok1", Map.of(c.arroz, dec("13")));

        falhaCom(Erro.LISTA_AGUARDANDO_REVISAO, () -> c.contagem.fechar(c.restaurante, contagem));

        // o Pedro nunca respondeu: não impede de fechar, e o tomate fica sem contagem
        c.listas.aceitar(c.restaurante, contagem, daMaria);
        c.contagem.fechar(c.restaurante, contagem);
        assertThat(c.contagem.necessidade(c.restaurante, contagem).semContagem()).extracting(item -> item.descricao())
                .contains("Tomate");
    }
}
