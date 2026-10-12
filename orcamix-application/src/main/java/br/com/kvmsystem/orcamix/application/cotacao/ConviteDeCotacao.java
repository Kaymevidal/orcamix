package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;

import java.net.URI;

/**
 * O link de um fornecedor, pronto para o usuário enviar.
 *
 * @param linkCotacao  a página que o fornecedor abre no celular
 * @param linkWhatsapp {@code wa.me} com a mensagem pré-preenchida; o usuário confere e envia
 */
public record ConviteDeCotacao(FornecedorId fornecedor, String nomeFornecedor, URI linkCotacao,
                               URI linkWhatsapp, boolean respondeu) {
}
