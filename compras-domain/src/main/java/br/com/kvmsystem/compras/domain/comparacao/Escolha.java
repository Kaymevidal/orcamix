package br.com.kvmsystem.compras.domain.comparacao;

import br.com.kvmsystem.compras.domain.Dinheiro;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * De quem comprar um item, a que preço e quanto.
 *
 * @param manual verdadeiro quando o usuário sobrescreveu a escolha do algoritmo
 */
public record Escolha(ItemId item, FornecedorId fornecedor, BigDecimal precoUnitario,
                      BigDecimal quantidade, OrigemPreco origem, boolean manual) {

    public Escolha {
        Objects.requireNonNull(item, "item é obrigatório");
        Objects.requireNonNull(fornecedor, "fornecedor é obrigatório");
        Objects.requireNonNull(precoUnitario, "precoUnitario é obrigatório");
        Objects.requireNonNull(quantidade, "quantidade é obrigatória");
        Objects.requireNonNull(origem, "origem é obrigatória");
    }

    static Escolha de(OfertaItem oferta, boolean manual) {
        OrigemPreco origem = switch (oferta.situacao()) {
            case COTADA -> OrigemPreco.COTADO;
            case SEM_RESPOSTA -> OrigemPreco.ESTIMADO;
            case INDISPONIVEL -> throw new IllegalArgumentException("oferta indisponível não pode ser escolhida");
        };
        if (!oferta.temPreco()) {
            throw new IllegalArgumentException("oferta sem preço não pode ser escolhida");
        }
        return new Escolha(oferta.item(), oferta.fornecedor(), oferta.precoUnitario(),
                oferta.quantidade(), origem, manual);
    }

    /** Preço × quantidade, em reais, arredondado ao centavo. */
    public BigDecimal total() {
        return Dinheiro.linha(precoUnitario, quantidade);
    }

    public boolean estimada() {
        return origem == OrigemPreco.ESTIMADO;
    }
}
