package br.com.kvmsystem.compras.domain.contagem;

public enum StatusContagem {
    /** Recebendo quantidades. */
    ABERTA,
    /** Encerrada pelo usuário. Não muda mais e pode virar cotação. */
    FECHADA
}
