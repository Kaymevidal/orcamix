package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * O preço que vale hoje para um produto de um fornecedor, já resolvido entre
 * tabela e promoção.
 *
 * @param promocional   se o valor veio de uma promoção
 * @param precoDeTabela o preço normal, que a tela mostra riscado quando há promoção
 * @param promoAte      último dia da promoção; nulo fora dela
 * @param publicadoEm   quando o fornecedor publicou o preço de tabela
 */
public record PrecoVigente(String produto, Unidade unidade, BigDecimal preco, boolean promocional,
                           BigDecimal precoDeTabela, LocalDate promoAte, BigDecimal quantidadeMinima,
                           Instant publicadoEm) {

    public static PrecoVigente deTabela(ItemDeCatalogo item) {
        return new PrecoVigente(item.produto(), item.unidade(), item.preco(), false,
                item.preco(), null, null, item.publicadoEm());
    }

    public static PrecoVigente dePromocao(ItemDeCatalogo item, Promocao promocao) {
        return new PrecoVigente(item.produto(), item.unidade(), promocao.preco(), true,
                item.preco(), promocao.fim(), promocao.quantidadeMinima(), item.publicadoEm());
    }

    /** Quanto a promoção tira do preço de tabela, em porcentagem. Zero fora dela. */
    public BigDecimal descontoPercentual() {
        if (!promocional || precoDeTabela == null || precoDeTabela.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return precoDeTabela.subtract(preco)
                .multiply(new BigDecimal("100"))
                .divide(precoDeTabela, 1, java.math.RoundingMode.HALF_UP);
    }
}
