package br.com.kvmsystem.orcamix.application.semana;

import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.application.port.PedidoRepository;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.indicadores.IndicadoresDeCompra;
import br.com.kvmsystem.orcamix.domain.indicadores.IndicadoresDeCompra.Economia;
import br.com.kvmsystem.orcamix.domain.indicadores.IndicadoresDeCompra.ValorDoEstoque;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Os números em reais da tela inicial: quanto custou a última compra, quanto
 * ela economizou (ou custou a mais) nos mesmos itens da compra anterior e
 * quanto vale o estoque contado. Só para o restaurante; só lê.
 */
public final class IndicadoresDaSemana {

    /** @param data o dia em que os pedidos da compra foram gerados */
    public record UltimaCompra(BigDecimal total, LocalDate data, int pedidos) {
    }

    /**
     * @param ultimaCompra    vazia até a primeira cotação virar pedido
     * @param economia        vazia até haver duas compras com algum item em comum
     * @param estoque         zero até a primeira contagem
     * @param dataDoEstoque   o dia da contagem usada no valor do estoque, vazio sem contagem
     */
    public record Indicadores(Optional<UltimaCompra> ultimaCompra, Optional<Economia> economia,
                              ValorDoEstoque estoque, Optional<LocalDate> dataDoEstoque) {
    }

    private final PedidoRepository pedidos;
    private final ContagemRepository contagens;
    private final HistoricoPrecoRepository historico;

    public IndicadoresDaSemana(PedidoRepository pedidos, ContagemRepository contagens,
                               HistoricoPrecoRepository historico) {
        this.pedidos = pedidos;
        this.contagens = contagens;
        this.historico = historico;
    }

    public Indicadores calcular(EstabelecimentoId estabelecimento) {
        List<List<Pedido>> compras = porCompra(pedidos.findUltimasCompras(estabelecimento, 2));
        Optional<UltimaCompra> ultima = compras.isEmpty() ? Optional.empty() : Optional.of(new UltimaCompra(
                IndicadoresDeCompra.total(compras.getFirst()),
                compras.getFirst().stream().map(Pedido::data).max(Comparator.naturalOrder()).orElseThrow(),
                compras.getFirst().size()));
        Optional<Economia> economia = compras.size() < 2 ? Optional.empty()
                : IndicadoresDeCompra.economia(compras.get(0), compras.get(1));

        Optional<Contagem> contagem = contagens.findMaisRecente(estabelecimento);
        ValorDoEstoque estoque = IndicadoresDeCompra.valorDoEstoque(
                contagem.map(Contagem::estoqueContado).orElse(Map.of()),
                contagem.isPresent() ? historico.findUltimosPrecos(estabelecimento) : Map.of());
        return new Indicadores(ultima, economia, estoque, contagem.map(Contagem::data));
    }

    /** Agrupa por cotação, mantendo a ordem em que o repositório devolveu (mais recente primeiro). */
    private static List<List<Pedido>> porCompra(List<Pedido> recentes) {
        Map<CotacaoId, List<Pedido>> porCotacao = new LinkedHashMap<>();
        recentes.forEach(pedido -> porCotacao.computeIfAbsent(pedido.cotacao(), c -> new ArrayList<>()).add(pedido));
        return List.copyOf(porCotacao.values());
    }
}
