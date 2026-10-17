package br.com.kvmsystem.orcamix.application.pagamento;

import java.math.BigDecimal;
import java.util.Objects;

/** O que a página de planos mostra antes do cadastro. */
public record ResumoDePrecos(BigDecimal mensal, BigDecimal anual, BigDecimal mensalEquivalenteAnual,
                             int diasDeTeste) {

    public ResumoDePrecos {
        Objects.requireNonNull(mensal, "mensal");
        Objects.requireNonNull(anual, "anual");
        Objects.requireNonNull(mensalEquivalenteAnual, "mensalEquivalenteAnual");
    }
}
