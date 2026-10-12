package br.com.kvmsystem.orcamix.domain.cotacao;

public enum StatusCotacao {
    /** Montada, links ainda não gerados. */
    RASCUNHO,
    /** Links gerados para os fornecedores; nenhuma resposta ainda. */
    ENVIADA,
    /** Pelo menos um fornecedor respondeu. */
    PARCIAL,
    /** Pedidos gerados. Não aceita mais resposta nem troca. */
    FECHADA;

    /** Cotação que ainda não virou pedido. Atualização do programa espera ela fechar. */
    public boolean emAndamento() {
        return this != FECHADA;
    }
}
