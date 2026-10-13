package br.com.kvmsystem.orcamix.application.conta;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;

/**
 * Quem entrou. A camada web guarda isto na sessão e passa o
 * {@code estabelecimento} para todo caso de uso: é daqui que vem o restaurante
 * de cada operação.
 */
public record UsuarioLogado(UsuarioId usuario, EstabelecimentoId estabelecimento, String nome) {
}
