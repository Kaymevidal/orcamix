package br.com.kvmsystem.compras.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Contas de dinheiro. Cada linha (preço × quantidade) é arredondada ao centavo
 * e os totais somam as linhas já arredondadas — é assim que a nota do
 * fornecedor vem, e o total da tela tem que bater com ela.
 */
public final class Dinheiro {

    /** Zero em reais, com escala 2, para que total vazio também saia como 0,00. */
    public static final BigDecimal ZERO = new BigDecimal("0.00");

    private Dinheiro() {
    }

    public static BigDecimal linha(BigDecimal precoUnitario, BigDecimal quantidade) {
        return precoUnitario.multiply(quantidade).setScale(2, RoundingMode.HALF_UP);
    }
}
