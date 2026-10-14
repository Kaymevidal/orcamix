package br.com.kvmsystem.orcamix.application.conta;

import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.port.CodificadorDeSenha;
import br.com.kvmsystem.orcamix.application.port.UsuarioRepository;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;

import java.util.Locale;
import java.util.Optional;

/**
 * Confere e-mail e senha. Qualquer falha devolve vazio, sem dizer o motivo: a
 * tela mostra sempre "e-mail ou senha incorretos", para não revelar quem tem
 * conta. Captcha e limite de tentativas ficam na camada web, antes daqui.
 *
 * <p>A entrada certa vai para a trilha de auditoria. A recusada não: gravar só
 * quando o e-mail existe faria a resposta demorar diferente, e o tempo
 * entregaria quem tem conta.
 */
public final class Autenticacao {

    private final UsuarioRepository usuarios;
    private final CodificadorDeSenha codificador;
    private final RegistroDeAtividades registro;
    /** Hash de uma senha que ninguém tem, para gastar o mesmo tempo quando o e-mail não existe. */
    private final String hashDeReferencia;

    public Autenticacao(UsuarioRepository usuarios, CodificadorDeSenha codificador, RegistroDeAtividades registro) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.registro = registro;
        this.hashDeReferencia = codificador.codificar("senha-de-referencia-que-ninguem-tem");
    }

    public Optional<UsuarioLogado> entrar(String email, String senha) {
        if (email == null || senha == null) {
            return Optional.empty();
        }
        Optional<Usuario> encontrado = usuarios.findByEmail(email.strip().toLowerCase(Locale.ROOT));
        if (encontrado.isEmpty()) {
            // confere mesmo assim: responder mais rápido entregaria que o e-mail não existe
            codificador.confere(senha, hashDeReferencia);
            return Optional.empty();
        }
        Usuario usuario = encontrado.get();
        boolean senhaConfere = codificador.confere(senha, usuario.senhaHash());
        if (!senhaConfere || !usuario.ativo()) {
            return Optional.empty();
        }
        registro.por(usuario.estabelecimento(), Autor.usuario(usuario.id(), usuario.nome()), TipoDeAtividade.ENTRADA,
                "Entrou com e-mail e senha");
        return Optional.of(new UsuarioLogado(usuario.id(), usuario.estabelecimento(), usuario.nome()));
    }
}
