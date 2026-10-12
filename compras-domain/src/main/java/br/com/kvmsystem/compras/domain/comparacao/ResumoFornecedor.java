package br.com.kvmsystem.compras.domain.comparacao;

import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;

import java.math.BigDecimal;

/**
 * Os números de um fornecedor na rodada, em dois recortes.
 *
 * <p><b>A resposta dele</b>, independente do que foi escolhido:
 *
 * @param totalCotado         quanto custaria comprar com ele tudo o que ele cotou
 * @param itensCotados        itens em que ele informou preço
 * @param itensIndisponiveis  itens que ele marcou como indisponíveis
 * @param itensSemResposta    itens em que ele ainda não respondeu
 * @param acimaDoMelhorPreco  nos itens que ele cotou, quanto ele está acima do menor preço
 *                            cotado na rodada. Zero: ele é o mais barato em tudo o que cotou
 *
 * <p><b>O pedido dele</b>, com as escolhas atuais:
 *
 * @param totalEscolhido             quanto vai ser comprado dele
 * @param itensEscolhidos            quantos itens vão para ele
 * @param escolhidoContemEstimativa  verdadeiro se algum desses itens entrou com preço estimado
 */
public record ResumoFornecedor(FornecedorId fornecedor,
                               BigDecimal totalCotado, int itensCotados, int itensIndisponiveis,
                               int itensSemResposta, BigDecimal acimaDoMelhorPreco,
                               BigDecimal totalEscolhido, int itensEscolhidos,
                               boolean escolhidoContemEstimativa) {

    /** Respondeu pelo menos um item, com preço ou como indisponível. */
    public boolean respondeu() {
        return itensCotados + itensIndisponiveis > 0;
    }
}
