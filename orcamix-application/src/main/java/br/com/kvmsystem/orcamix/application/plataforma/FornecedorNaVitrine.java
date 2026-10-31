package br.com.kvmsystem.orcamix.application.plataforma;

import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;

/**
 * Um fornecedor da plataforma como o restaurante o vê na vitrine.
 *
 * <p>O tipo é a fronteira, como em {@code CotacaoParaResponder} e
 * {@code ListaParaContar}: e-mail e telefone do fornecedor <strong>não estão
 * aqui</strong>. São dado de contato (LGPD) e o pedido sai pelo portal, então a
 * vitrine não precisa deles — e o que o tipo não carrega não vaza na tela.
 *
 * @param produtosPublicados quantos produtos ele tem disponíveis hoje
 * @param promocoesNoAr      quantas promoções dele valem hoje
 */
public record FornecedorNaVitrine(ContaDeFornecedorId id, String nome, Cidade cidadeBase,
                                  int produtosPublicados, int promocoesNoAr) {
}
