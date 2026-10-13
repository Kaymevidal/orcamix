package br.com.kvmsystem.orcamix.domain.usuario;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.util.Objects;

/**
 * Quem entra no sistema pelo restaurante, com e-mail e senha. O e-mail é o
 * login e é único no sistema inteiro. A senha nunca passa por aqui: só o hash,
 * que o domínio guarda sem saber como foi feito.
 *
 * <p>Funcionário e fornecedor não são usuários: entram por link.
 */
public final class Usuario {

    private final UsuarioId id;
    private final EstabelecimentoId estabelecimento;
    private String nome;
    private final String email;
    private String senhaHash;
    private boolean ativo;

    /** Reconstrói um usuário existente. */
    public Usuario(UsuarioId id, EstabelecimentoId estabelecimento, String nome, String email, String senhaHash,
                   boolean ativo) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.estabelecimento = Objects.requireNonNull(estabelecimento, "estabelecimento é obrigatório");
        this.nome = Validacoes.exigirTexto(nome, "nome");
        this.email = Validacoes.exigirEmail(email, "email");
        this.senhaHash = Validacoes.exigirTexto(senhaHash, "senhaHash");
        this.ativo = ativo;
    }

    public static Usuario novo(EstabelecimentoId estabelecimento, String nome, String email, String senhaHash) {
        return new Usuario(UsuarioId.novo(), estabelecimento, nome, email, senhaHash, true);
    }

    public void trocarSenha(String novoHash) {
        this.senhaHash = Validacoes.exigirTexto(novoHash, "senhaHash");
    }

    public void alterarNome(String nome) {
        this.nome = Validacoes.exigirTexto(nome, "nome");
    }

    public void desativar() {
        this.ativo = false;
    }

    public void reativar() {
        this.ativo = true;
    }

    public UsuarioId id() {
        return id;
    }

    public EstabelecimentoId estabelecimento() {
        return estabelecimento;
    }

    public String nome() {
        return nome;
    }

    /** Sempre em minúsculas. */
    public String email() {
        return email;
    }

    public String senhaHash() {
        return senhaHash;
    }

    public boolean ativo() {
        return ativo;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Usuario outro && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    /** Sem o hash: toString vai para log. */
    @Override
    public String toString() {
        return "Usuario[" + email + ", id=" + id + "]";
    }
}
