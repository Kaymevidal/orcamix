package br.com.kvmsystem.orcamix.domain.necessidade;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Regra 1 — quanto comprar.
 *
 * <pre>
 * quantidadeAComprar = max(0, consumoSemanal - estoqueContado)
 * </pre>
 *
 * arredondada para cima até o múltiplo da embalagem mínima do fornecedor.
 *
 * <p>Item ativo sem contagem na rodada não entra na cotação: comprar o consumo
 * inteiro de um item não contado é pior que não comprar.
 */
public final class CalculoNecessidade {

    private CalculoNecessidade() {
    }

    /**
     * Calcula a necessidade da rodada.
     *
     * @param itens          itens cadastrados; os inativos são ignorados
     * @param estoqueContado quantidade contada por item. Item ausente do mapa, ou
     *                       com valor nulo, conta como não contado. Zero é contagem válida
     */
    public static ResultadoNecessidade calcular(Collection<Item> itens, Map<ItemId, BigDecimal> estoqueContado) {
        Objects.requireNonNull(itens, "itens é obrigatório");
        Objects.requireNonNull(estoqueContado, "estoqueContado é obrigatório");

        List<Necessidade> aComprar = new ArrayList<>();
        List<Item> semContagem = new ArrayList<>();

        for (Item item : itens) {
            if (!item.ativo()) {
                continue;
            }
            BigDecimal contado = estoqueContado.get(item.id());
            if (contado == null) {
                semContagem.add(item);
                continue;
            }
            BigDecimal quantidade = quantidadeNecessaria(item.consumoSemanal(), contado);
            if (quantidade.signum() > 0) {
                aComprar.add(new Necessidade(item, contado, quantidade));
            }
        }
        return new ResultadoNecessidade(aComprar, semContagem);
    }

    /** {@code max(0, consumoSemanal - estoqueContado)}. Nunca devolve negativo. */
    public static BigDecimal quantidadeNecessaria(BigDecimal consumoSemanal, BigDecimal estoqueContado) {
        Validacoes.exigirNaoNegativo(consumoSemanal, "consumoSemanal");
        Validacoes.exigirNaoNegativo(estoqueContado, "estoqueContado");
        BigDecimal diferenca = consumoSemanal.subtract(estoqueContado);
        return diferenca.signum() > 0 ? diferenca : BigDecimal.ZERO;
    }

    /**
     * Sobe a quantidade até o próximo múltiplo da embalagem. Pedir 2,3 caixas
     * não existe: vira 3. Zero continua zero.
     */
    public static BigDecimal arredondarParaEmbalagem(BigDecimal quantidade, BigDecimal embalagemMinima) {
        Validacoes.exigirNaoNegativo(quantidade, "quantidade");
        Validacoes.exigirPositivo(embalagemMinima, "embalagemMinima");
        BigDecimal embalagens = quantidade.divide(embalagemMinima, 0, RoundingMode.CEILING);
        return embalagens.multiply(embalagemMinima);
    }
}
