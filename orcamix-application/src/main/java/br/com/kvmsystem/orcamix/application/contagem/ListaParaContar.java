package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.util.List;

/**
 * O que o funcionário vê na página da contagem — e nada além disso. Consumo
 * semanal, preço e qualquer número do restaurante não têm campo aqui: o tipo é
 * a fronteira.
 *
 * @param podeEnviar falso depois que o responsável aceitou a lista ou fechou a contagem
 * @param itens      na ordem do estoque: por local, depois por nome
 */
public record ListaParaContar(String nomeEstabelecimento, String nomeFuncionario, StatusListaDeContagem status,
                              boolean podeEnviar, List<ItemParaContar> itens) {

    public ListaParaContar {
        itens = List.copyOf(itens);
    }

    /** @param quantidadeInformada o que ele já enviou antes, para corrigir; nula se ainda não informou */
    public record ItemParaContar(ItemId item, String descricao, Unidade unidade, String localEstoque,
                                 BigDecimal quantidadeInformada) {
    }
}
