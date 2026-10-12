package br.com.kvmsystem.orcamix.domain.comparacao;

import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Regra 2 — de quem comprar.
 *
 * <ol>
 *   <li>Entre os fornecedores que responderam e marcaram o item como disponível,
 *       vence o menor preço unitário.</li>
 *   <li>Se nenhum fornecedor cotou o item, vale o menor último preço praticado
 *       entre os que não responderam, marcado como {@link OrigemPreco#ESTIMADO}.
 *       Estimativa nunca vence preço cotado.</li>
 *   <li>Em empate de preço, vence quem já ganhou mais itens na mesma rodada —
 *       menos pedidos separados. Os itens sem empate são decididos antes, para
 *       que a contagem não dependa da ordem dos itens.</li>
 *   <li>Persistindo o empate, vence o fornecedor que aparece primeiro nas ofertas
 *       do item. Quem chama decide essa ordem (por nome, por exemplo).</li>
 * </ol>
 *
 * <p>Pedido mínimo não é decidido aqui: o resultado expõe o total por fornecedor
 * e o usuário consolida com {@link ResultadoComparacao#sobrescrever}.
 */
public final class ComparacaoPrecos {

    private ComparacaoPrecos() {
    }

    public static ResultadoComparacao comparar(Collection<OfertaItem> ofertas) {
        Objects.requireNonNull(ofertas, "ofertas é obrigatório");
        Map<ItemId, List<OfertaItem>> ofertasPorItem = agruparPorItem(ofertas);

        Map<ItemId, Escolha> escolhas = new HashMap<>();
        Map<ItemId, List<OfertaItem>> empatados = new LinkedHashMap<>();
        Map<FornecedorId, Integer> vitorias = new HashMap<>();

        for (var entrada : ofertasPorItem.entrySet()) {
            List<OfertaItem> melhores = melhoresOfertas(entrada.getValue());
            if (melhores.size() == 1) {
                OfertaItem vencedora = melhores.getFirst();
                escolhas.put(entrada.getKey(), Escolha.de(vencedora, false));
                vitorias.merge(vencedora.fornecedor(), 1, Integer::sum);
            } else if (melhores.size() > 1) {
                empatados.put(entrada.getKey(), melhores);
            }
        }

        for (var entrada : empatados.entrySet()) {
            OfertaItem vencedora = desempatar(entrada.getValue(), vitorias);
            escolhas.put(entrada.getKey(), Escolha.de(vencedora, false));
            vitorias.merge(vencedora.fornecedor(), 1, Integer::sum);
        }

        return new ResultadoComparacao(ofertasPorItem, escolhas);
    }

    private static Map<ItemId, List<OfertaItem>> agruparPorItem(Collection<OfertaItem> ofertas) {
        record Par(ItemId item, FornecedorId fornecedor) {
        }
        Map<ItemId, List<OfertaItem>> porItem = new LinkedHashMap<>();
        Set<Par> vistos = new HashSet<>();
        for (OfertaItem oferta : ofertas) {
            Objects.requireNonNull(oferta, "oferta nula");
            if (!vistos.add(new Par(oferta.item(), oferta.fornecedor()))) {
                throw new IllegalArgumentException(
                        "oferta duplicada: item " + oferta.item() + ", fornecedor " + oferta.fornecedor());
            }
            porItem.computeIfAbsent(oferta.item(), id -> new ArrayList<>()).add(oferta);
        }
        return porItem;
    }

    /** As ofertas de menor preço do item, já com a preferência de cotado sobre estimado. Vazia se não há preço. */
    private static List<OfertaItem> melhoresOfertas(List<OfertaItem> ofertasDoItem) {
        List<OfertaItem> candidatas = ofertasDoItem.stream()
                .filter(o -> o.situacao() == SituacaoOferta.COTADA)
                .toList();
        if (candidatas.isEmpty()) {
            candidatas = ofertasDoItem.stream()
                    .filter(o -> o.situacao() == SituacaoOferta.SEM_RESPOSTA && o.temPreco())
                    .toList();
        }
        if (candidatas.isEmpty()) {
            return List.of();
        }
        BigDecimal menor = candidatas.stream()
                .map(OfertaItem::precoUnitario)
                .min(Comparator.naturalOrder())
                .orElseThrow();
        // compareTo, não equals: 10.0 e 10.00 são o mesmo preço
        return candidatas.stream()
                .filter(o -> o.precoUnitario().compareTo(menor) == 0)
                .toList();
    }

    private static OfertaItem desempatar(List<OfertaItem> empatadas, Map<FornecedorId, Integer> vitorias) {
        OfertaItem melhor = empatadas.getFirst();
        int maisVitorias = vitorias.getOrDefault(melhor.fornecedor(), 0);
        for (OfertaItem oferta : empatadas) {
            int v = vitorias.getOrDefault(oferta.fornecedor(), 0);
            if (v > maisVitorias) {
                melhor = oferta;
                maisVitorias = v;
            }
        }
        return melhor;
    }
}
