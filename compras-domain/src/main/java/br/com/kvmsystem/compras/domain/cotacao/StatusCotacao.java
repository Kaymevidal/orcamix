package br.com.kvmsystem.compras.domain.cotacao;

public enum StatusCotacao {
    /** Montada na Estação, ainda não publicada no Relay. */
    RASCUNHO,
    /** Publicada; links enviados, nenhuma resposta ainda. */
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
