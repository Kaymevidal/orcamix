package br.com.kvmsystem.orcamix.domain.contagem;

public enum StatusListaDeContagem {
    /** Link enviado ao funcionário; ele ainda não mandou as quantidades. */
    ENVIADA,
    /** O funcionário mandou as quantidades; espera a revisão do responsável. */
    RECEBIDA,
    /** O responsável pediu para contar de novo. O mesmo link volta a aceitar envio. */
    DEVOLVIDA,
    /** O responsável aceitou: as quantidades entraram na contagem. */
    ACEITA
}
