package br.com.kvmsystem.compras.domain.pedido;

import br.com.kvmsystem.compras.domain.Dinheiro;
import br.com.kvmsystem.compras.domain.comparacao.Escolha;
import br.com.kvmsystem.compras.domain.comparacao.OrigemPreco;
import br.com.kvmsystem.compras.domain.comparacao.ResultadoComparacao;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.historico.HistoricoPreco;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** O pedido a um fornecedor, saído das escolhas do painel de comparação. */
public final class Pedido {

    private final PedidoId id;
    private final CotacaoId cotacao;
    private final FornecedorId fornecedor;
    private final LocalDate data;
    private StatusPedido status;
    private final List<PedidoItem> itens;

    /** Reconstrói um pedido existente. */
    public Pedido(PedidoId id, CotacaoId cotacao, FornecedorId fornecedor, LocalDate data,
                  StatusPedido status, List<PedidoItem> itens) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.cotacao = Objects.requireNonNull(cotacao, "cotacao é obrigatória");
        this.fornecedor = Objects.requireNonNull(fornecedor, "fornecedor é obrigatório");
        this.data = Objects.requireNonNull(data, "data é obrigatória");
        this.status = Objects.requireNonNull(status, "status é obrigatório");
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("pedido sem itens");
        }
        this.itens = List.copyOf(itens);
    }

    /** Um pedido por fornecedor, com as escolhas atuais do painel. */
    public static List<Pedido> gerar(CotacaoId cotacao, ResultadoComparacao comparacao, LocalDate data) {
        Map<FornecedorId, List<PedidoItem>> porFornecedor = new LinkedHashMap<>();
        for (Escolha escolha : comparacao.escolhas()) {
            porFornecedor.computeIfAbsent(escolha.fornecedor(), f -> new ArrayList<>())
                    .add(new PedidoItem(escolha.item(), escolha.quantidade(), escolha.precoUnitario(), escolha.origem()));
        }
        List<Pedido> pedidos = new ArrayList<>();
        porFornecedor.forEach((fornecedor, itens) -> pedidos.add(
                new Pedido(PedidoId.novo(), cotacao, fornecedor, data, StatusPedido.RASCUNHO, itens)));
        return List.copyOf(pedidos);
    }

    public void marcarEnviado() {
        if (status != StatusPedido.RASCUNHO) {
            throw new IllegalStateException("pedido " + id + " já foi enviado");
        }
        status = StatusPedido.ENVIADO;
    }

    public void marcarRecebido() {
        if (status != StatusPedido.ENVIADO) {
            throw new IllegalStateException("pedido " + id + " não está aguardando entrega (" + status + ")");
        }
        status = StatusPedido.RECEBIDO;
    }

    /**
     * Os preços deste pedido que entram no histórico. Só os cotados: um preço
     * estimado não foi confirmado pelo fornecedor e, se entrasse, viraria a
     * estimativa da próxima rodada sem ninguém ter praticado.
     */
    public List<HistoricoPreco> precosPraticados() {
        return itens.stream()
                .filter(item -> item.origem() == OrigemPreco.COTADO)
                .map(item -> new HistoricoPreco(item.item(), fornecedor, item.precoUnitario(), data))
                .toList();
    }

    public BigDecimal total() {
        return itens.stream().map(PedidoItem::total).reduce(Dinheiro.ZERO, BigDecimal::add);
    }

    public boolean contemEstimativa() {
        return itens.stream().anyMatch(item -> item.origem() == OrigemPreco.ESTIMADO);
    }

    public PedidoId id() {
        return id;
    }

    public CotacaoId cotacao() {
        return cotacao;
    }

    public FornecedorId fornecedor() {
        return fornecedor;
    }

    public LocalDate data() {
        return data;
    }

    public StatusPedido status() {
        return status;
    }

    public List<PedidoItem> itens() {
        return itens;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Pedido outro && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
