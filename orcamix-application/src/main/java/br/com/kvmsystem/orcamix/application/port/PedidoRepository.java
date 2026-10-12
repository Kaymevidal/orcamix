package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;

import java.util.List;
import java.util.Optional;

public interface PedidoRepository {

    Optional<Pedido> findById(PedidoId id);

    List<Pedido> findByCotacao(CotacaoId cotacao);

    void save(Pedido pedido);
}
