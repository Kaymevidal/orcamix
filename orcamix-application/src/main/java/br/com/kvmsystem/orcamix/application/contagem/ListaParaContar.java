package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.util.List;

/**
 * O que o funcionário vê na página da contagem — e nada além disso. Consumo
 * semanal, preço, quantidades e qualquer número do restaurante não têm campo
 * aqui: o tipo é a fronteira.
 *
 * @param podeEnviar falso depois que ele enviou: o link vale para um envio só
 * @param itens      na ordem do estoque, por local e depois por nome. Vazio depois
 *                   do envio — ele não volta a ver a lista
 */
public record ListaParaContar(String nomeEstabelecimento, String nomeFuncionario, boolean podeEnviar,
                              List<ItemParaContar> itens) {

    public ListaParaContar {
        itens = List.copyOf(itens);
    }

    public record ItemParaContar(ItemId item, String descricao, Unidade unidade, String localEstoque) {
    }
}
