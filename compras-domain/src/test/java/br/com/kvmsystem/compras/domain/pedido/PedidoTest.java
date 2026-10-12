package br.com.kvmsystem.compras.domain.pedido;

import br.com.kvmsystem.compras.domain.comparacao.ComparacaoPrecos;
import br.com.kvmsystem.compras.domain.comparacao.OfertaItem;
import br.com.kvmsystem.compras.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.compras.domain.comparacao.ResultadoComparacao;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.historico.HistoricoPreco;
import br.com.kvmsystem.compras.domain.item.ItemId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class PedidoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 13);

    private final CotacaoId cotacao = CotacaoId.novo();
    private final ItemId arroz = ItemId.novo();
    private final ItemId feijao = ItemId.novo();
    private final ItemId oleo = ItemId.novo();
    private final ItemId sal = ItemId.novo();
    private final FornecedorId atacado = FornecedorId.novo();
    private final FornecedorId mercearia = FornecedorId.novo();

    /** Arroz e feijão com o atacado; óleo estimado com a mercearia; sal sem oferta. */
    private ResultadoComparacao painel() {
        return ComparacaoPrecos.comparar(List.of(
                OfertaItem.cotada(arroz, atacado, new BigDecimal("5.00"), new BigDecimal("10")),
                OfertaItem.cotada(arroz, mercearia, new BigDecimal("5.50"), new BigDecimal("10")),
                OfertaItem.cotada(feijao, atacado, new BigDecimal("7.35"), new BigDecimal("3")),
                OfertaItem.indisponivel(oleo, atacado, new BigDecimal("2")),
                OfertaItem.semResposta(oleo, mercearia, new BigDecimal("8.90"), new BigDecimal("2")),
                OfertaItem.indisponivel(sal, atacado, BigDecimal.ONE)));
    }

    @Test
    void geraUmPedidoPorFornecedorComOPrecoCongelado() {
        List<Pedido> pedidos = Pedido.gerar(cotacao, painel(), HOJE);

        assertThat(pedidos).extracting(Pedido::fornecedor).containsExactly(atacado, mercearia);
        assertThat(pedidos).allSatisfy(p -> {
            assertThat(p.status()).isEqualTo(StatusPedido.RASCUNHO);
            assertThat(p.cotacao()).isEqualTo(cotacao);
            assertThat(p.data()).isEqualTo(HOJE);
        });

        Pedido doAtacado = pedidos.getFirst();
        assertThat(doAtacado.itens())
                .extracting(PedidoItem::item, PedidoItem::precoUnitario, PedidoItem::origem)
                .containsExactly(
                        tuple(arroz, new BigDecimal("5.00"), OrigemPreco.COTADO),
                        tuple(feijao, new BigDecimal("7.35"), OrigemPreco.COTADO));
        assertThat(doAtacado.total()).isEqualTo(new BigDecimal("72.05"));
        assertThat(doAtacado.contemEstimativa()).isFalse();
        assertThat(pedidos.get(1).contemEstimativa()).isTrue();
    }

    @Test
    void trocaDoUsuarioVaiParaOPedido() {
        List<Pedido> pedidos = Pedido.gerar(cotacao, painel().sobrescrever(arroz, mercearia), HOJE);

        Pedido daMercearia = pedidos.stream().filter(p -> p.fornecedor().equals(mercearia)).findFirst().orElseThrow();
        assertThat(daMercearia.itens()).extracting(PedidoItem::item).containsExactly(arroz, oleo);
        assertThat(daMercearia.total()).isEqualTo(new BigDecimal("72.80"));
    }

    @Test
    void historicoGuardaSoPrecoCotado() {
        List<Pedido> pedidos = Pedido.gerar(cotacao, painel(), HOJE);

        assertThat(pedidos.getFirst().precosPraticados()).containsExactly(
                new HistoricoPreco(arroz, atacado, new BigDecimal("5.00"), HOJE),
                new HistoricoPreco(feijao, atacado, new BigDecimal("7.35"), HOJE));
        assertThat(pedidos.get(1).precosPraticados()).isEmpty();
    }

    @Test
    void ciclo() {
        Pedido pedido = Pedido.gerar(cotacao, painel(), HOJE).getFirst();

        assertThatThrownBy(pedido::marcarRecebido).isInstanceOf(IllegalStateException.class);
        pedido.marcarEnviado();
        assertThat(pedido.status()).isEqualTo(StatusPedido.ENVIADO);
        assertThatThrownBy(pedido::marcarEnviado).isInstanceOf(IllegalStateException.class);
        pedido.marcarRecebido();
        assertThat(pedido.status()).isEqualTo(StatusPedido.RECEBIDO);
    }

    @Test
    void semEscolhasNaoHaPedido() {
        ResultadoComparacao vazio = ComparacaoPrecos.comparar(List.of(OfertaItem.indisponivel(sal, atacado, BigDecimal.ONE)));

        assertThat(Pedido.gerar(cotacao, vazio, HOJE)).isEmpty();
    }
}
