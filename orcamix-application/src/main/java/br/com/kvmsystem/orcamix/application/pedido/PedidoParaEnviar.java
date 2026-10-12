package br.com.kvmsystem.orcamix.application.pedido;

import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;

import java.math.BigDecimal;
import java.net.URI;

/**
 * Um pedido pronto para o usuário conferir e enviar pelo WhatsApp.
 *
 * @param texto            a mensagem que vai para o fornecedor — itens e quantidades, sem preço
 * @param total            só para a tela do restaurante; não vai na mensagem
 * @param contemEstimativa algum item entrou com o último preço praticado, não confirmado
 */
public record PedidoParaEnviar(PedidoId pedido, String nomeFornecedor, String texto, URI linkWhatsapp,
                               BigDecimal total, boolean contemEstimativa) {
}
