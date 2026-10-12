package br.com.kvmsystem.orcamix.domain.contagem;

public enum StatusListaDeContagem {
    /** Link aberto: o funcionário ainda não enviou. */
    ENVIADA,
    /** O funcionário enviou e o link fechou. Espera a revisão do responsável. */
    RECEBIDA,
    /** O responsável aceitou: as quantidades entraram na contagem. */
    ACEITA
}
