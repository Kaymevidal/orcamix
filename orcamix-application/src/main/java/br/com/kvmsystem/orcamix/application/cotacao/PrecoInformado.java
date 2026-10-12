package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;

/**
 * Uma linha do formulário do fornecedor, como chegou da página.
 *
 * @param preco     nulo se ele deixou em branco
 * @param naoTenho  marcou que não tem o item; vale mais que o preço
 */
public record PrecoInformado(ItemId item, BigDecimal preco, boolean naoTenho, String observacao) {

    /** Nem preço nem "não tenho": o item fica sem resposta. */
    public boolean emBranco() {
        return !naoTenho && preco == null;
    }
}
