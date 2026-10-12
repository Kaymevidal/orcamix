package br.com.kvmsystem.orcamix.domain.comparacao;

/** Como um fornecedor respondeu sobre um item na rodada. */
public enum SituacaoOferta {
    /** Respondeu, tem o item e informou preço. */
    COTADA,
    /** Respondeu e marcou o item como indisponível. */
    INDISPONIVEL,
    /** Ainda não respondeu. Pode carregar o último preço praticado como estimativa. */
    SEM_RESPOSTA
}
