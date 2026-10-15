package br.com.kvmsystem.orcamix.application.conta;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Quem entrou. A camada web guarda isto na sessão e passa o
 * {@code estabelecimento} para todo caso de uso: é daqui que vem o restaurante
 * de cada operação.
 *
 * @param carimbo marca da senha com que ele entrou. Trocar a senha muda o
 *                carimbo, e as sessões abertas com a senha antiga deixam de valer
 *                ({@link Autenticacao#continuaValida}). Não serve para descobrir a senha
 */
public record UsuarioLogado(UsuarioId usuario, EstabelecimentoId estabelecimento, String nome, String carimbo) {

    public UsuarioLogado {
        Objects.requireNonNull(usuario, "usuario é obrigatório");
        Objects.requireNonNull(estabelecimento, "estabelecimento é obrigatório");
        Objects.requireNonNull(carimbo, "carimbo é obrigatório");
    }

    public static UsuarioLogado de(Usuario usuario) {
        return new UsuarioLogado(usuario.id(), usuario.estabelecimento(), usuario.nome(), carimboDe(usuario));
    }

    static String carimboDe(Usuario usuario) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256")
                    .digest(usuario.senhaHash().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 é obrigatório em toda JVM", e);
        }
    }
}
