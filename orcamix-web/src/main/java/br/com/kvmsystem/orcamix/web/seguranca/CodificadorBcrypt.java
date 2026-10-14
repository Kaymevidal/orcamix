package br.com.kvmsystem.orcamix.web.seguranca;

import br.com.kvmsystem.orcamix.application.port.CodificadorDeSenha;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;

/**
 * A senha vira hash com bcrypt, que é lento de propósito: quem roubar o banco
 * não consegue testar milhões de senhas por segundo. O custo 12 leva algumas
 * centenas de milissegundos num servidor comum.
 *
 * <p>O bcrypt só lê os primeiros 72 bytes da senha. Senha maior que isso é
 * recusada em vez de ser cortada em silêncio.
 */
public final class CodificadorBcrypt implements CodificadorDeSenha {

    public static final int TAMANHO_MAXIMO_EM_BYTES = 72;
    private static final int CUSTO = 12;

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(CUSTO);

    @Override
    public String codificar(String senha) {
        if (!cabeNoBcrypt(senha)) {
            throw new IllegalArgumentException("senha maior que " + TAMANHO_MAXIMO_EM_BYTES + " bytes");
        }
        return bcrypt.encode(senha);
    }

    @Override
    public boolean confere(String senha, String hash) {
        if (!cabeNoBcrypt(senha) || hash == null) {
            return false;
        }
        return bcrypt.matches(senha, hash);
    }

    public static boolean cabeNoBcrypt(String senha) {
        return senha != null && senha.getBytes(StandardCharsets.UTF_8).length <= TAMANHO_MAXIMO_EM_BYTES;
    }
}
