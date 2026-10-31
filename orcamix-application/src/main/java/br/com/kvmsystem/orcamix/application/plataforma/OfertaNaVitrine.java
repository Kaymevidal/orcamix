package br.com.kvmsystem.orcamix.application.plataforma;

import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;
import br.com.kvmsystem.orcamix.domain.plataforma.PrecoVigente;

/**
 * O preço de um produto em um fornecedor, para o restaurante comparar.
 *
 * <p>Existe só do lado do restaurante. O fornecedor nunca recebe uma lista
 * destas: ele não vê preço de concorrente nem a própria posição.
 */
public record OfertaNaVitrine(ContaDeFornecedorId fornecedor, String nomeDoFornecedor, PrecoVigente preco) {
}
