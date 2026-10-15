package br.com.kvmsystem.orcamix.domain.contagem;

import br.com.kvmsystem.orcamix.domain.item.ItemId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContagemTest {

    private final ItemId arroz = ItemId.novo();
    private final ItemId feijao = ItemId.novo();

    @Test
    void contagemNovaNasceAbertaEVazia() {
        Contagem contagem = Contagem.abrir(LocalDate.of(2026, 10, 11), "João");

        assertThat(contagem.aberta()).isTrue();
        assertThat(contagem.estoqueContado()).isEmpty();
        assertThat(contagem.responsavel()).isEqualTo("João");
    }

    @Test
    void recontarSubstituiEZeroEContagemValida() {
        Contagem contagem = Contagem.abrir(LocalDate.now(), null);

        contagem.registrar(arroz, new BigDecimal("5"));
        contagem.registrar(arroz, new BigDecimal("4.5"));
        contagem.registrar(feijao, BigDecimal.ZERO);

        assertThat(contagem.quantidadeContada(arroz)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("4.5"));
        assertThat(contagem.quantidadeContada(feijao)).hasValueSatisfying(q -> assertThat(q).isZero());
        assertThat(contagem.estoqueContado()).containsOnlyKeys(arroz, feijao);
    }

    @Test
    void desfazerVoltaOItemParaNaoContado() {
        Contagem contagem = Contagem.abrir(LocalDate.now(), null);
        contagem.registrar(arroz, BigDecimal.TEN);

        contagem.desfazer(arroz);

        assertThat(contagem.quantidadeContada(arroz)).isEmpty();
    }

    @Test
    void quantidadeNegativaERejeitada() {
        Contagem contagem = Contagem.abrir(LocalDate.now(), null);

        assertThatThrownBy(() -> contagem.registrar(arroz, new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void contagemFechadaNaoMudaMais() {
        Contagem contagem = Contagem.abrir(LocalDate.now(), null);
        contagem.registrar(arroz, BigDecimal.TEN);
        contagem.fechar();

        assertThat(contagem.status()).isEqualTo(StatusContagem.FECHADA);
        assertThatThrownBy(() -> contagem.registrar(feijao, BigDecimal.ONE)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> contagem.desfazer(arroz)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(contagem::fechar).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void reabrirGuardaOQueFoiContadoEVoltaAAceitarCorrecao() {
        Contagem contagem = Contagem.abrir(LocalDate.now(), null);
        contagem.registrar(arroz, BigDecimal.TEN);
        contagem.fechar();

        contagem.reabrir();

        assertThat(contagem.aberta()).isTrue();
        assertThat(contagem.quantidadeContada(arroz)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("10"));
        contagem.registrar(arroz, new BigDecimal("8"));
        assertThat(contagem.quantidadeContada(arroz)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("8"));
        assertThatThrownBy(contagem::reabrir).isInstanceOf(IllegalStateException.class);
    }
}
