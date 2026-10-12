package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.cotacao.RespostaItem;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;

import java.time.Instant;
import java.util.List;

/** O que um fornecedor enviou pela página da cotação, como o Relay guardou. */
public record RespostaFornecedor(FornecedorId fornecedor, Instant respondidaEm, List<RespostaItem> itens) {

    public RespostaFornecedor {
        itens = List.copyOf(itens);
    }
}
