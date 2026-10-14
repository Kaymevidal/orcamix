package br.com.kvmsystem.orcamix.domain.auditoria;

/** Os grupos em que a trilha pode ser filtrada. */
public enum CategoriaDeAtividade {

    ACESSO("Acesso"),
    CADASTRO("Cadastros"),
    CONTAGEM("Contagem"),
    COTACAO("Cotação"),
    PEDIDO("Pedidos");

    private final String descricao;

    CategoriaDeAtividade(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }
}
