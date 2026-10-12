package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.pedido.Pedido;
import br.com.kvmsystem.compras.domain.pedido.PedidoId;

import java.util.List;
import java.util.Optional;

public interface PedidoRepository {

    Optional<Pedido> findById(PedidoId id);

    List<Pedido> findByCotacao(CotacaoId cotacao);

    void save(Pedido pedido);
}
