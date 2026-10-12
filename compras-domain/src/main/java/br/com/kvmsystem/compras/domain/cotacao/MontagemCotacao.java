package br.com.kvmsystem.compras.domain.cotacao;

import br.com.kvmsystem.compras.domain.item.Item;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Resultado de montar a rodada a partir da necessidade.
 *
 * @param cotacao            vazia quando nenhum item a comprar tem fornecedor
 * @param itensSemFornecedor itens que precisam ser comprados mas nenhum fornecedor ativo vende.
 *                           Ficam fora da cotação e a tela avisa
 */
public record MontagemCotacao(Optional<Cotacao> cotacao, List<Item> itensSemFornecedor) {

    public MontagemCotacao {
        Objects.requireNonNull(cotacao, "cotacao é obrigatório");
        itensSemFornecedor = List.copyOf(itensSemFornecedor);
    }
}
