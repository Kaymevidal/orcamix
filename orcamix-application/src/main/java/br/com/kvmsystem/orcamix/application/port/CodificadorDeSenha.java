package br.com.kvmsystem.orcamix.application.port;

/**
 * Transforma a senha em hash forte e confere uma senha contra o hash. A senha
 * em texto nunca é guardada. Quem implementa é a camada web, com bcrypt ou
 * argon2 do Spring Security.
 */
public interface CodificadorDeSenha {

    String codificar(String senha);

    boolean confere(String senha, String hash);
}
