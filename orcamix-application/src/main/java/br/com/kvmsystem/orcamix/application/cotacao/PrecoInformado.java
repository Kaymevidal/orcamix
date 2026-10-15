package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.domain.cotacao.RespostaItem;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.List;

/**
 * Uma linha do formulário de preços — o do fornecedor pelo link, ou o do
 * restaurante lançando por ele.
 *
 * @param preco     nulo se ficou em branco
 * @param naoTenho  marcou que não tem o item; vale mais que o preço
 */
public record PrecoInformado(ItemId item, BigDecimal preco, boolean naoTenho, String observacao) {

    /** Nem preço nem "não tenho": o item fica sem resposta. */
    public boolean emBranco() {
        return !naoTenho && preco == null;
    }

    /**
     * As respostas do formulário: item em branco fica de fora (sem resposta),
     * "não tenho" vira indisponível, e preço precisa ser maior que zero.
     */
    static List<RespostaItem> respostas(List<PrecoInformado> precos) {
        for (PrecoInformado preco : precos) {
            if (!preco.naoTenho() && preco.preco() != null && preco.preco().signum() <= 0) {
                throw new ErroDeAplicacao(Erro.PRECO_INVALIDO, "item " + preco.item() + ": " + preco.preco());
            }
        }
        return precos.stream()
                .filter(preco -> !preco.emBranco())
                .map(preco -> preco.naoTenho()
                        ? new RespostaItem(preco.item(), false, null, preco.observacao())
                        : new RespostaItem(preco.item(), true, preco.preco(), preco.observacao()))
                .toList();
    }
}
