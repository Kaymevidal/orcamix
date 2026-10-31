package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Preço promocional de um item do catálogo, com começo, fim e quantidade mínima.
 *
 * <p>A promoção não apaga o preço normal: ela vale enquanto está no período e o
 * preço de tabela volta sozinho no dia seguinte ao fim. Sem isso, promoção
 * esquecida vira prejuízo do fornecedor.
 */
public final class Promocao {

    private final String produto;
    private final BigDecimal preco;
    private final LocalDate inicio;
    private final LocalDate fim;
    private final BigDecimal quantidadeMinima;
    private final String observacao;
    private boolean encerrada;

    public Promocao(String produto, BigDecimal preco, LocalDate inicio, LocalDate fim,
                    BigDecimal quantidadeMinima, String observacao, boolean encerrada) {
        this.produto = Validacoes.exigirTexto(produto, "produto");
        this.preco = Validacoes.exigirPositivo(preco, "preço promocional");
        this.inicio = Objects.requireNonNull(inicio, "início é obrigatório");
        this.fim = Objects.requireNonNull(fim, "fim é obrigatório");
        if (fim.isBefore(inicio)) {
            throw new IllegalArgumentException("fim da promoção não pode ser antes do início");
        }
        this.quantidadeMinima = quantidadeMinima == null ? null
                : Validacoes.exigirPositivo(quantidadeMinima, "quantidade mínima");
        this.observacao = Validacoes.textoOpcional(observacao);
        this.encerrada = encerrada;
    }

    public static Promocao nova(String produto, BigDecimal preco, LocalDate inicio, LocalDate fim) {
        return new Promocao(produto, preco, inicio, fim, null, null, false);
    }

    public boolean vigenteEm(LocalDate dia) {
        Objects.requireNonNull(dia, "dia é obrigatório");
        return !encerrada && !dia.isBefore(inicio) && !dia.isAfter(fim);
    }

    /**
     * A promoção só vale a partir da quantidade mínima. Abaixo dela, o preço é
     * o de tabela — e é por isso que o painel mostra a mínima junto do preço.
     */
    public boolean valePara(BigDecimal quantidade) {
        if (quantidadeMinima == null) {
            return true;
        }
        return quantidade != null && quantidade.compareTo(quantidadeMinima) >= 0;
    }

    public void encerrar() {
        this.encerrada = true;
    }

    public String produto() {
        return produto;
    }

    public BigDecimal preco() {
        return preco;
    }

    public LocalDate inicio() {
        return inicio;
    }

    public LocalDate fim() {
        return fim;
    }

    public BigDecimal quantidadeMinima() {
        return quantidadeMinima;
    }

    public String observacao() {
        return observacao;
    }

    public boolean encerrada() {
        return encerrada;
    }
}
