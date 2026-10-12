package br.com.kvmsystem.compras.domain.comparacao;

/** De onde veio o preço de uma escolha. Estimado nunca é exibido como cotado. */
public enum OrigemPreco {
    /** Informado pelo fornecedor nesta rodada. */
    COTADO,
    /** Último preço praticado com um fornecedor que não respondeu. */
    ESTIMADO
}
