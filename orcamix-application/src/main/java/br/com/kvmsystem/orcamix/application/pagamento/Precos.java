package br.com.kvmsystem.orcamix.application.pagamento;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Preços do OrçaFood: mensal R$ 149; anual = 10 meses (R$ 1.490), equivalente a
 * R$ 124,17/mês (1.490 ÷ 12) — dois meses grátis.
 */
public final class Precos {

    public static final BigDecimal MENSAL = new BigDecimal("149.00");
    public static final int MESES_PAGOS_NO_ANUAL = 10;
    public static final int DIAS_DE_TESTE = 30;

    private Precos() {
    }

    public static BigDecimal valorDo(Plano plano) {
        if (plano == Plano.ANUAL) {
            return anual();
        }
        return MENSAL;
    }

    public static BigDecimal anual() {
        return MENSAL.multiply(BigDecimal.valueOf(MESES_PAGOS_NO_ANUAL)).setScale(2, RoundingMode.UNNECESSARY);
    }

    /** Quanto o anual custa por mês se espalhar pelos 12 meses do ano. */
    public static BigDecimal mensalEquivalenteDoAnual() {
        return anual().divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
    }
}
