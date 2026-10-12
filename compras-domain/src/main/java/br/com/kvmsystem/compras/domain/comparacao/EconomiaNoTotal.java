package br.com.kvmsystem.compras.domain.comparacao;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Aviso de que a escolha de um item, feita pelo menor preço por unidade, não é
 * a mais barata no total — em geral porque o fornecedor escolhido só vende em
 * embalagem maior. O sistema não troca sozinho: a unidade a mais pode ser bem-vinda
 * na semana seguinte. Mostra a conta e o usuário decide.
 *
 * @param escolha     a escolha atual, pelo menor preço por unidade
 * @param alternativa a oferta de menor total para o mesmo item
 */
public record EconomiaNoTotal(Escolha escolha, OfertaItem alternativa) {

    public EconomiaNoTotal {
        Objects.requireNonNull(escolha, "escolha é obrigatória");
        Objects.requireNonNull(alternativa, "alternativa é obrigatória");
    }

    public BigDecimal totalAlternativa() {
        return alternativa.total().orElseThrow();
    }

    /** Quanto se deixa de gastar trocando para a alternativa. Sempre positivo. */
    public BigDecimal economia() {
        return escolha.total().subtract(totalAlternativa());
    }
}
