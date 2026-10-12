package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.item.Unidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Tudo o que sobe para a nuvem numa rodada — e nada além disso. Estoque,
 * consumo, histórico de preços e qualquer total do restaurante não têm campo
 * aqui, e é de propósito: o tipo é a fronteira.
 */
public record CotacaoParaPublicar(CotacaoId cotacao, Instant prazoLimite, List<FornecedorParaCotar> fornecedores) {

    public CotacaoParaPublicar {
        fornecedores = List.copyOf(fornecedores);
    }

    /** O que um fornecedor vê na página dele: só os próprios itens. */
    public record FornecedorParaCotar(FornecedorId fornecedor, String nome, String telefoneWhatsapp,
                                      List<ItemParaCotar> itens) {

        public FornecedorParaCotar {
            itens = List.copyOf(itens);
        }
    }

    public record ItemParaCotar(ItemId item, String descricao, Unidade unidade, BigDecimal quantidade) {
    }
}
