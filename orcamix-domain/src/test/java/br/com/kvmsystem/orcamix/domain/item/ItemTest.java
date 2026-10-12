package br.com.kvmsystem.orcamix.domain.item;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ItemTest {

    @Test
    void itemNovoNasceAtivoComIdentidade() {
        Item item = Item.novo("  Arroz agulhinha  ", Unidade.KG, new BigDecimal("20"));

        assertThat(item.id()).isNotNull();
        assertThat(item.ativo()).isTrue();
        assertThat(item.descricao()).isEqualTo("Arroz agulhinha");
        assertThat(item.categoria()).isNull();
    }

    @Test
    void desativarNaoApagaEPodeVoltar() {
        Item item = Item.novo("Arroz", Unidade.KG, BigDecimal.TEN);

        item.desativar();
        assertThat(item.ativo()).isFalse();

        item.reativar();
        assertThat(item.ativo()).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void descricaoObrigatoria(String descricao) {
        assertThatThrownBy(() -> Item.novo(descricao, Unidade.KG, BigDecimal.TEN))
                .isInstanceOfAny(IllegalArgumentException.class, NullPointerException.class);
    }

    @Test
    void consumoSemanalNaoPodeSerNegativo() {
        Item item = Item.novo("Arroz", Unidade.KG, BigDecimal.TEN);

        assertThatThrownBy(() -> item.alterarConsumoSemanal(new BigDecimal("-0.1")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(item.consumoSemanal()).isEqualByComparingTo("10");
    }

    @Test
    void unidadeObrigatoria() {
        assertThatThrownBy(() -> Item.novo("Arroz", null, BigDecimal.TEN))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void igualdadePelaIdentidade() {
        ItemId id = ItemId.novo();
        Item a = new Item(id, "Arroz", Unidade.KG, null, null, BigDecimal.TEN, true);
        Item b = new Item(id, "Arroz renomeado", Unidade.KG, "Grãos", "Despensa", BigDecimal.ONE, false);

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(Item.novo("Arroz", Unidade.KG, BigDecimal.TEN));
    }
}
