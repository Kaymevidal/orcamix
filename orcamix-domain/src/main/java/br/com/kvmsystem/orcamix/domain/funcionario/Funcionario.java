package br.com.kvmsystem.orcamix.domain.funcionario;

import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.util.Objects;

/**
 * Funcionário do restaurante que recebe pelo WhatsApp uma lista de itens para
 * contar. Não tem login: entra pelo link.
 *
 * <p>Nunca é apagado: sai de uso com {@link #desativar()}, para não quebrar a
 * referência das contagens antigas.
 */
public final class Funcionario {

    private final FuncionarioId id;
    private String nome;
    private String telefoneWhatsapp;
    private boolean ativo;

    /** Reconstrói um funcionário existente, com todos os campos. */
    public Funcionario(FuncionarioId id, String nome, String telefoneWhatsapp, boolean ativo) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.nome = Validacoes.exigirTexto(nome, "nome");
        this.telefoneWhatsapp = Validacoes.exigirTelefoneE164(telefoneWhatsapp, "telefoneWhatsapp");
        this.ativo = ativo;
    }

    /** Cadastra um funcionário novo, ativo, com identidade gerada. */
    public static Funcionario novo(String nome, String telefoneWhatsapp) {
        return new Funcionario(FuncionarioId.novo(), nome, telefoneWhatsapp, true);
    }

    public void alterarNome(String nome) {
        this.nome = Validacoes.exigirTexto(nome, "nome");
    }

    public void alterarTelefoneWhatsapp(String telefoneWhatsapp) {
        this.telefoneWhatsapp = Validacoes.exigirTelefoneE164(telefoneWhatsapp, "telefoneWhatsapp");
    }

    public void desativar() {
        this.ativo = false;
    }

    public void reativar() {
        this.ativo = true;
    }

    public FuncionarioId id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    public String telefoneWhatsapp() {
        return telefoneWhatsapp;
    }

    public boolean ativo() {
        return ativo;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Funcionario outro && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Funcionario[" + nome + ", id=" + id + "]";
    }
}
