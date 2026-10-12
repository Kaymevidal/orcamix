package br.com.kvmsystem.orcamix.domain.item;

/**
 * Unidade de medida de um item. Enum, nunca texto livre: "kg" e "Kg" como
 * texto quebram a comparação de preço por unidade em silêncio.
 */
public enum Unidade {
    KG("quilo", "kg"),
    UN("unidade", "un"),
    CX("caixa", "cx"),
    L("litro", "L"),
    MACO("maço", "maço");

    private final String descricao;
    private final String sigla;

    Unidade(String descricao, String sigla) {
        this.descricao = descricao;
        this.sigla = sigla;
    }

    public String descricao() {
        return descricao;
    }

    /** Como aparece ao lado da quantidade: "10 kg", "3 cx". */
    public String sigla() {
        return sigla;
    }
}
