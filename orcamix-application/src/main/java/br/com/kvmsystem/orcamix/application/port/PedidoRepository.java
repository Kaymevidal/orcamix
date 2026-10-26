package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;

import java.util.List;
import java.util.Optional;

public interface PedidoRepository {

    Optional<Pedido> findById(EstabelecimentoId estabelecimento, PedidoId id);

    List<Pedido> findByCotacao(EstabelecimentoId estabelecimento, CotacaoId cotacao);

    /**
     * Os pedidos das últimas {@code compras} cotações que viraram pedido, da
     * compra mais recente para a mais antiga. Só para leitura (tela inicial):
     * não trava as linhas.
     */
    List<Pedido> findUltimasCompras(EstabelecimentoId estabelecimento, int compras);

    void save(EstabelecimentoId estabelecimento, Pedido pedido);
}
