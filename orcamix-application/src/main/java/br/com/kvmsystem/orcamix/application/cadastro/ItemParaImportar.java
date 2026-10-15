package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;

/** Uma linha da planilha que o restaurante colou, já lida: o que vira um item novo. */
public record ItemParaImportar(String descricao, Unidade unidade, String categoria, String localEstoque,
                               BigDecimal consumoSemanal) {
}
