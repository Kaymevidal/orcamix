package br.com.kvmsystem.compras.domain.pedido;

public enum StatusPedido {
    /** Gerado a partir do painel, ainda não enviado ao fornecedor. */
    RASCUNHO,
    /** Mensagem aberta no WhatsApp para o usuário conferir e enviar. */
    ENVIADO,
    /** Mercadoria chegou. */
    RECEBIDO
}
