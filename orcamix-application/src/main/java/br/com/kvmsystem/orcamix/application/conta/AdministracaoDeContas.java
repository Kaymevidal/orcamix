package br.com.kvmsystem.orcamix.application.conta;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.CodificadorDeSenha;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.port.UsuarioRepository;
import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;

import java.time.ZoneId;

/**
 * Contas criadas e mantidas por nós, por comando de administração — é como o
 * MVP funciona: sem cadastro público e sem e-mail. Quando o cadastro público
 * entrar (SaaS), ele reaproveita as mesmas regras.
 */
public final class AdministracaoDeContas {

    static final int TAMANHO_MINIMO_DA_SENHA = 8;

    private final EstabelecimentoRepository estabelecimentos;
    private final UsuarioRepository usuarios;
    private final CodificadorDeSenha codificador;
    private final TransactionRunner transacao;

    public AdministracaoDeContas(EstabelecimentoRepository estabelecimentos, UsuarioRepository usuarios,
                                 CodificadorDeSenha codificador, TransactionRunner transacao) {
        this.estabelecimentos = estabelecimentos;
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.transacao = transacao;
    }

    /** Cria o restaurante e o primeiro usuário dele. */
    public EstabelecimentoId criarConta(String nomeDoRestaurante, ZoneId fuso, String nomeDoUsuario, String email,
                                        String senha) {
        String emailNormalizado = normalizarEmail(email);
        exigirSenhaForte(senha);
        return transacao.inTransaction(() -> {
            if (usuarios.findByEmail(emailNormalizado).isPresent()) {
                throw new ErroDeAplicacao(Erro.EMAIL_EM_USO, emailNormalizado);
            }
            Estabelecimento restaurante = ErroDeAplicacao.validando(() -> Estabelecimento.novo(nomeDoRestaurante, fuso));
            Usuario usuario = ErroDeAplicacao.validando(() ->
                    Usuario.novo(restaurante.id(), nomeDoUsuario, emailNormalizado, codificador.codificar(senha)));
            estabelecimentos.save(restaurante);
            usuarios.save(usuario);
            return restaurante.id();
        });
    }

    /** Senha esquecida: no MVP, nós redefinimos. */
    public void redefinirSenha(String email, String novaSenha) {
        String emailNormalizado = normalizarEmail(email);
        exigirSenhaForte(novaSenha);
        transacao.runInTransaction(() -> {
            Usuario usuario = usuarios.findByEmail(emailNormalizado)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.USUARIO_NAO_ENCONTRADO, emailNormalizado));
            usuario.trocarSenha(codificador.codificar(novaSenha));
            usuarios.save(usuario);
        });
    }

    private static String normalizarEmail(String email) {
        try {
            return Validacoes.exigirEmail(email, "email");
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ErroDeAplicacao(Erro.EMAIL_INVALIDO, String.valueOf(email), e);
        }
    }

    private static void exigirSenhaForte(String senha) {
        if (senha == null || senha.length() < TAMANHO_MINIMO_DA_SENHA) {
            throw new ErroDeAplicacao(Erro.SENHA_FRACA, null);
        }
    }
}
