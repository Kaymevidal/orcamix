package br.com.kvmsystem.orcamix.domain.cotacao;

public enum StatusCotacao {
    /** Montada, links ainda não gerados. */
    RASCUNHO,
    /** Links gerados para os fornecedores; nenhuma resposta ainda. */
    ENVIADA,
    /** Pelo menos um fornecedor respondeu. */
    PARCIAL,
    /** Pedidos gerados. Não aceita mais resposta nem troca. */
    FECHADA,
    /** Desistiu desta rodada sem gerar pedido: os links fecham, e a contagem pode ser cotada de novo. */
    CANCELADA;

    /** Cotação que ainda não virou pedido nem foi cancelada. Só pode haver uma por restaurante. */
    public boolean emAndamento() {
        return this != FECHADA && this != CANCELADA;
    }
}
