package br.com.kvmsystem.compras.domain.item;

import br.com.kvmsystem.compras.domain.Validacoes;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Item que o estabelecimento compra.
 *
 * <p>Nunca é apagado: sai de uso com {@link #desativar()}, para não quebrar a
 * referência do histórico de preços e dos pedidos antigos.
 *
 * <p>A unidade não muda depois do cadastro. Trocar KG por CX num item com
 * histórico tornaria todos os preços antigos incomparáveis; o caminho é
 * desativar e cadastrar um item novo.
 */
public final class Item {

    private final ItemId id;
    private final Unidade unidade;
    private String descricao;
    private String categoria;
    private String localEstoque;
    private BigDecimal consumoSemanal;
    private boolean ativo;

    /** Reconstrói um item existente, com todos os campos. */
    public Item(ItemId id, String descricao, Unidade unidade, String categoria,
                String localEstoque, BigDecimal consumoSemanal, boolean ativo) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.unidade = Objects.requireNonNull(unidade, "unidade é obrigatória");
        this.descricao = Validacoes.exigirTexto(descricao, "descricao");
        this.categoria = Validacoes.textoOpcional(categoria);
        this.localEstoque = Validacoes.textoOpcional(localEstoque);
        this.consumoSemanal = Validacoes.exigirNaoNegativo(consumoSemanal, "consumoSemanal");
        this.ativo = ativo;
    }

    /** Cadastra um item novo, ativo, com identidade gerada. */
    public static Item novo(String descricao, Unidade unidade, BigDecimal consumoSemanal) {
        return new Item(ItemId.novo(), descricao, unidade, null, null, consumoSemanal, true);
    }

    public void alterarDescricao(String descricao) {
        this.descricao = Validacoes.exigirTexto(descricao, "descricao");
    }

    public void alterarCategoria(String categoria) {
        this.categoria = Validacoes.textoOpcional(categoria);
    }

    public void alterarLocalEstoque(String localEstoque) {
        this.localEstoque = Validacoes.textoOpcional(localEstoque);
    }

    public void alterarConsumoSemanal(BigDecimal consumoSemanal) {
        this.consumoSemanal = Validacoes.exigirNaoNegativo(consumoSemanal, "consumoSemanal");
    }

    public void desativar() {
        this.ativo = false;
    }

    public void reativar() {
        this.ativo = true;
    }

    public ItemId id() {
        return id;
    }

    public String descricao() {
        return descricao;
    }

    public Unidade unidade() {
        return unidade;
    }

    public String categoria() {
        return categoria;
    }

    public String localEstoque() {
        return localEstoque;
    }

    public BigDecimal consumoSemanal() {
        return consumoSemanal;
    }

    public boolean ativo() {
        return ativo;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Item outro && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Item[" + descricao + " (" + unidade + "), id=" + id + "]";
    }
}
