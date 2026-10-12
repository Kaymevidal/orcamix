package br.com.kvmsystem.compras.domain.comparacao;

import java.math.BigDecimal;

/**
 * Quanto a compra inteira vai custar com as escolhas atuais.
 *
 * @param total             soma de todas as escolhas atuais, em reais
 * @param totalSugerido     quanto custaria se nenhuma escolha tivesse sido trocada
 * @param itensEscolhidos   itens que têm fornecedor definido
 * @param itensTrocados     itens em que o usuário trocou o fornecedor sugerido
 * @param itensSemOferta    itens que ninguém cotou e não têm último preço — ficam fora do total
 * @param contemEstimativa  verdadeiro se algum item entrou com preço estimado
 */
public record ResumoCompra(BigDecimal total, BigDecimal totalSugerido, int itensEscolhidos,
                           int itensTrocados, int itensSemOferta, boolean contemEstimativa) {

    /**
     * Quanto as trocas do usuário custam a mais (positivo) ou a menos (negativo)
     * que a sugestão. É o preço de escolher por qualidade, prazo ou relacionamento.
     */
    public BigDecimal diferencaParaSugestao() {
        return total.subtract(totalSugerido);
    }
}
