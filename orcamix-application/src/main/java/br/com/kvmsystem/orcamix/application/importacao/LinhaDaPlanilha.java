package br.com.kvmsystem.orcamix.application.importacao;

import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Um produto lido da planilha do restaurante, já entendido pela camada web.
 *
 * @param unidade           obrigatória para item novo; para item já cadastrado, se vier, tem que ser a do cadastro
 * @param consumoSemanal    vazio vale zero no item novo
 * @param quantidadeContada o estoque contado; vazio quando a planilha não traz
 */
public record LinhaDaPlanilha(String descricao, Unidade unidade, String categoria, String localEstoque,
                              BigDecimal consumoSemanal, BigDecimal quantidadeContada) {

    public LinhaDaPlanilha {
        Objects.requireNonNull(descricao, "descricao é obrigatória");
    }
}
