package br.com.kvmsystem.compras.domain.necessidade;

import br.com.kvmsystem.compras.domain.item.Item;

import java.util.List;

/**
 * Resultado do cálculo da rodada.
 *
 * @param aComprar     itens contados com necessidade maior que zero — são os que entram na cotação
 * @param semContagem  itens ativos que não foram contados. Ficam fora da cotação e a tela avisa quantos são
 */
public record ResultadoNecessidade(List<Necessidade> aComprar, List<Item> semContagem) {

    public ResultadoNecessidade {
        aComprar = List.copyOf(aComprar);
        semContagem = List.copyOf(semContagem);
    }

    public int quantidadeSemContagem() {
        return semContagem.size();
    }
}
