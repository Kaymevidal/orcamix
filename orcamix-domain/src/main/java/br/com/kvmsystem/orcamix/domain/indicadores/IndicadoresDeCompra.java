package br.com.kvmsystem.orcamix.domain.indicadores;

import br.com.kvmsystem.orcamix.domain.Dinheiro;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoItem;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Os números em reais da tela inicial. Uma "compra" é o conjunto de pedidos
 * gerados de uma mesma cotação.
 *
 * <p>A economia compara só o que dá para comparar: o mesmo item, pago agora e
 * na compra anterior, multiplicado pela quantidade comprada agora. Comparar o
 * total de uma semana com o da outra mediria quanto se comprou, não quanto se
 * pagou.
 */
public final class IndicadoresDeCompra {

    /**
     * @param valor           positivo quando a compra saiu mais barata que a anterior; negativo quando saiu mais cara
     * @param itensComparados quantos itens estavam nas duas compras
     */
    public record Economia(BigDecimal valor, int itensComparados) {

        public Economia {
            Objects.requireNonNull(valor, "valor é obrigatório");
        }

        public boolean economizou() {
            return valor.signum() > 0;
        }

        public boolean pagouAMais() {
            return valor.signum() < 0;
        }
    }

    /**
     * @param valor         quantidade contada × último preço praticado, somando os itens que têm preço
     * @param itensComPreco itens contados com quantidade e com preço praticado
     * @param itensSemPreco itens contados com quantidade, mas que nunca foram comprados — ficam fora do valor
     */
    public record ValorDoEstoque(BigDecimal valor, int itensComPreco, int itensSemPreco) {

        public ValorDoEstoque {
            Objects.requireNonNull(valor, "valor é obrigatório");
        }
    }

    private IndicadoresDeCompra() {
    }

    public static BigDecimal total(List<Pedido> compra) {
        return compra.stream().map(Pedido::total).reduce(Dinheiro.ZERO, BigDecimal::add);
    }

    /**
     * Quanto a compra atual custou a menos (ou a mais) do que custaria pelos
     * preços da anterior. Vazio quando nenhum item aparece nas duas.
     */
    public static Optional<Economia> economia(List<Pedido> atual, List<Pedido> anterior) {
        Map<ItemId, BigDecimal> precoAnterior = new HashMap<>();
        anterior.forEach(pedido -> pedido.itens()
                .forEach(item -> precoAnterior.put(item.item(), item.precoUnitario())));
        BigDecimal diferenca = Dinheiro.ZERO;
        int comparados = 0;
        for (Pedido pedido : atual) {
            for (PedidoItem item : pedido.itens()) {
                BigDecimal antes = precoAnterior.get(item.item());
                if (antes != null) {
                    diferenca = diferenca.add(Dinheiro.linha(antes, item.quantidade())).subtract(item.total());
                    comparados++;
                }
            }
        }
        return comparados == 0 ? Optional.empty() : Optional.of(new Economia(diferenca, comparados));
    }

    /** Item contado com zero não pesa no valor nem conta como "sem preço". */
    public static ValorDoEstoque valorDoEstoque(Map<ItemId, BigDecimal> contado, Map<ItemId, BigDecimal> ultimoPreco) {
        BigDecimal valor = Dinheiro.ZERO;
        int comPreco = 0;
        int semPreco = 0;
        for (Map.Entry<ItemId, BigDecimal> contagem : contado.entrySet()) {
            if (contagem.getValue().signum() <= 0) {
                continue;
            }
            BigDecimal preco = ultimoPreco.get(contagem.getKey());
            if (preco == null) {
                semPreco++;
            } else {
                valor = valor.add(Dinheiro.linha(preco, contagem.getValue()));
                comPreco++;
            }
        }
        return new ValorDoEstoque(valor, comPreco, semPreco);
    }
}
