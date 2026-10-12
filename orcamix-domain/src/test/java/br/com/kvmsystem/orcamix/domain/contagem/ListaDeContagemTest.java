package br.com.kvmsystem.orcamix.domain.contagem;

import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A contagem dividida entre funcionários, cada um com sua lista e seu link. */
class ListaDeContagemTest {

    private static final Instant AGORA = Instant.parse("2026-10-11T21:00:00Z");

    private final ItemId arroz = ItemId.novo();
    private final ItemId feijao = ItemId.novo();
    private final ItemId tomate = ItemId.novo();
    private final FuncionarioId maria = FuncionarioId.novo();
    private final FuncionarioId pedro = FuncionarioId.novo();
    private final Contagem contagem = Contagem.abrir(LocalDate.of(2026, 10, 11), "João");

    @Test
    void listaNovaEsperaOFuncionario() {
        ListaDeContagem lista = contagem.enviarLista(maria, List.of(arroz, feijao), "tok-maria");

        assertThat(lista.status()).isEqualTo(StatusListaDeContagem.ENVIADA);
        assertThat(lista.itens()).containsExactly(arroz, feijao);
        assertThat(contagem.listaPorToken("tok-maria")).contains(lista);
        assertThat(contagem.listaPorToken("outro")).isEmpty();
    }

    @Test
    void cadaItemSoPodeEstarEmUmaLista() {
        contagem.enviarLista(maria, List.of(arroz, feijao), "tok-maria");

        assertThat(contagem.itensEmOutraLista(List.of(tomate, feijao))).containsExactly(feijao);
        assertThatThrownBy(() -> contagem.enviarLista(pedro, List.of(tomate, feijao), "tok-pedro"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(contagem.listas()).hasSize(1);
    }

    @Test
    void listaVaziaOuComItemRepetidoERecusada() {
        assertThatThrownBy(() -> contagem.enviarLista(maria, List.of(), "tok"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> contagem.enviarLista(maria, List.of(arroz, arroz), "tok"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void quantidadeDoFuncionarioSoEntraQuandoOResponsavelAceita() {
        ListaDeContagem lista = contagem.enviarLista(maria, List.of(arroz, feijao), "tok-maria");

        contagem.receberLista("tok-maria", Map.of(arroz, new BigDecimal("13"), feijao, new BigDecimal("4")), AGORA);
        assertThat(contagem.lista(lista.id()).orElseThrow().status()).isEqualTo(StatusListaDeContagem.RECEBIDA);
        assertThat(contagem.estoqueContado()).isEmpty();

        contagem.aceitarLista(lista.id());
        assertThat(contagem.lista(lista.id()).orElseThrow().status()).isEqualTo(StatusListaDeContagem.ACEITA);
        assertThat(contagem.quantidadeContada(arroz)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("13"));
        assertThat(contagem.quantidadeContada(feijao)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("4"));
    }

    @Test
    void linkFechaDepoisDoPrimeiroEnvio() {
        contagem.enviarLista(maria, List.of(arroz), "tok-maria");

        contagem.receberLista("tok-maria", Map.of(arroz, new BigDecimal("13")), AGORA);

        ListaDeContagem lista = contagem.listaPorToken("tok-maria").orElseThrow();
        assertThat(lista.aceitaEnvio()).isFalse();
        assertThatThrownBy(() -> contagem.receberLista("tok-maria", Map.of(arroz, new BigDecimal("31")),
                AGORA.plusSeconds(60))).isInstanceOf(IllegalStateException.class);
        assertThat(contagem.listaPorToken("tok-maria").orElseThrow().quantidadesInformadas().get(arroz))
                .isEqualByComparingTo("13");
    }

    @Test
    void itemEmBrancoFicaSemContagem() {
        ListaDeContagem lista = contagem.enviarLista(maria, List.of(arroz, feijao), "tok-maria");
        contagem.receberLista("tok-maria", Map.of(arroz, BigDecimal.ZERO), AGORA);

        contagem.aceitarLista(lista.id());

        assertThat(contagem.lista(lista.id()).orElseThrow().itensSemQuantidade()).containsExactly(feijao);
        assertThat(contagem.estoqueContado()).containsOnlyKeys(arroz);
    }

    @Test
    void recontagemGeraLinkNovoEOAntigoDeixaDeValer() {
        ListaDeContagem lista = contagem.enviarLista(maria, List.of(arroz), "tok-maria");
        contagem.receberLista("tok-maria", Map.of(arroz, new BigDecimal("130")), AGORA);

        contagem.pedirRecontagem(lista.id(), "tok-maria-2");

        ListaDeContagem recontagem = contagem.lista(lista.id()).orElseThrow();
        assertThat(recontagem.status()).isEqualTo(StatusListaDeContagem.ENVIADA);
        assertThat(recontagem.token()).isEqualTo("tok-maria-2");
        assertThat(recontagem.quantidadesInformadas()).isEmpty();
        assertThat(recontagem.recebidaEm()).isEmpty();
        assertThat(contagem.listaPorToken("tok-maria")).isEmpty();
        assertThatThrownBy(() -> contagem.receberLista("tok-maria", Map.of(arroz, BigDecimal.ONE), AGORA))
                .isInstanceOf(IllegalArgumentException.class);

        contagem.receberLista("tok-maria-2", Map.of(arroz, new BigDecimal("13")), AGORA.plusSeconds(600));
        contagem.aceitarLista(lista.id());
        assertThat(contagem.quantidadeContada(arroz)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("13"));
    }

    @Test
    void listaAceitaNaoMudaMais() {
        ListaDeContagem lista = contagem.enviarLista(maria, List.of(arroz), "tok-maria");
        contagem.receberLista("tok-maria", Map.of(arroz, BigDecimal.ONE), AGORA);
        contagem.aceitarLista(lista.id());

        assertThat(contagem.lista(lista.id()).orElseThrow().aceitaEnvio()).isFalse();
        assertThatThrownBy(() -> contagem.receberLista("tok-maria", Map.of(arroz, BigDecimal.TEN), AGORA))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> contagem.pedirRecontagem(lista.id(), "tok-novo")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void soAceitaOuPedeRecontagemDeListaRecebida() {
        ListaDeContagem lista = contagem.enviarLista(maria, List.of(arroz), "tok-maria");

        assertThatThrownBy(() -> contagem.aceitarLista(lista.id())).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> contagem.pedirRecontagem(lista.id(), "tok-novo")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void funcionarioNaoInformaItemForaDaListaNemQuantidadeNegativa() {
        contagem.enviarLista(maria, List.of(arroz), "tok-maria");

        assertThatThrownBy(() -> contagem.receberLista("tok-maria", Map.of(tomate, BigDecimal.ONE), AGORA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> contagem.receberLista("tok-maria", Map.of(arroz, new BigDecimal("-1")), AGORA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> contagem.receberLista("tok-errado", Map.of(arroz, BigDecimal.ONE), AGORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoFechaComListaEsperandoRevisao() {
        ListaDeContagem daMaria = contagem.enviarLista(maria, List.of(arroz), "tok-maria");
        contagem.enviarLista(pedro, List.of(tomate), "tok-pedro");
        contagem.receberLista("tok-maria", Map.of(arroz, BigDecimal.ONE), AGORA);

        assertThatThrownBy(contagem::fechar).isInstanceOf(IllegalStateException.class);

        // o Pedro nunca respondeu: não impede de fechar, o tomate fica sem contagem
        contagem.aceitarLista(daMaria.id());
        contagem.fechar();
        assertThat(contagem.quantidadeContada(tomate)).isEmpty();
    }

    @Test
    void contagemFechadaNaoRecebeLista() {
        contagem.enviarLista(maria, List.of(arroz), "tok-maria");
        contagem.fechar();

        assertThatThrownBy(() -> contagem.receberLista("tok-maria", Map.of(arroz, BigDecimal.ONE), AGORA))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> contagem.enviarLista(pedro, List.of(tomate), "tok"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void reconstrucaoRecusaItemEmDuasListas() {
        ListaDeContagem uma = new ListaDeContagem(ListaDeContagemId.novo(), maria, "a", List.of(arroz),
                StatusListaDeContagem.ENVIADA, Map.of(), null);
        ListaDeContagem outra = new ListaDeContagem(ListaDeContagemId.novo(), pedro, "b", List.of(arroz),
                StatusListaDeContagem.ENVIADA, Map.of(), null);

        assertThatThrownBy(() -> new Contagem(ContagemId.novo(), LocalDate.now(), null, StatusContagem.ABERTA,
                Map.of(), List.of(uma, outra))).isInstanceOf(IllegalArgumentException.class);
    }
}
