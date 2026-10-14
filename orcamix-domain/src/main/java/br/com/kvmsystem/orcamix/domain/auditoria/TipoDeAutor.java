package br.com.kvmsystem.orcamix.domain.auditoria;

/** Quem pode fazer algo no sistema: o usuário do restaurante, ou quem entrou por link. */
public enum TipoDeAutor {

    USUARIO("Usuário"),
    FUNCIONARIO("Funcionário"),
    FORNECEDOR("Fornecedor");

    private final String descricao;

    TipoDeAutor(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }
}
