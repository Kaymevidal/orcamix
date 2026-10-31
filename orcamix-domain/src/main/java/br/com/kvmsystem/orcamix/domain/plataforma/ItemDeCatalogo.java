package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Um produto que o fornecedor vende, com o preço que ele publicou.
 *
 * <p>O preço publicado não vence: fica valendo até o fornecedor mudar. Em
 * troca, {@link #publicadoEm()} vai para a tela do restaurante, que vê de
 * quando é aquele número antes de decidir. E o pedido ainda passa pela
 * confirmação do fornecedor, que é onde um preço velho é corrigido.
 */
public final class ItemDeCatalogo {

    private final String produto;
    private final Unidade unidade;
    private BigDecimal preco;
    private String marca;
    private Instant publicadoEm;
    private boolean disponivel;

    public ItemDeCatalogo(String produto, Unidade unidade, BigDecimal preco, String marca,
                          Instant publicadoEm, boolean disponivel) {
        this.produto = Validacoes.exigirTexto(produto, "produto");
        this.unidade = Objects.requireNonNull(unidade, "unidade é obrigatória");
        this.preco = Validacoes.exigirPositivo(preco, "preço");
        this.marca = Validacoes.textoOpcional(marca);
        this.publicadoEm = Objects.requireNonNull(publicadoEm, "publicadoEm é obrigatório");
        this.disponivel = disponivel;
    }

    public static ItemDeCatalogo publicado(String produto, Unidade unidade, BigDecimal preco,
                                           Instant quando) {
        return new ItemDeCatalogo(produto, unidade, preco, null, quando, true);
    }

    /** Muda o preço e carimba a data: é a data que o restaurante vê. */
    public void republicar(BigDecimal preco, Instant quando) {
        this.preco = Validacoes.exigirPositivo(preco, "preço");
        this.publicadoEm = Objects.requireNonNull(quando, "quando é obrigatório");
        this.disponivel = true;
    }

    /** Em falta: continua no catálogo, some da comparação. */
    public void marcarIndisponivel() {
        this.disponivel = false;
    }

    public void marcarDisponivel(Instant quando) {
        this.disponivel = true;
        this.publicadoEm = Objects.requireNonNull(quando, "quando é obrigatório");
    }

    public void alterarMarca(String marca) {
        this.marca = Validacoes.textoOpcional(marca);
    }

    public String produto() {
        return produto;
    }

    public Unidade unidade() {
        return unidade;
    }

    public BigDecimal preco() {
        return preco;
    }

    public String marca() {
        return marca;
    }

    public Instant publicadoEm() {
        return publicadoEm;
    }

    public boolean disponivel() {
        return disponivel;
    }
}
