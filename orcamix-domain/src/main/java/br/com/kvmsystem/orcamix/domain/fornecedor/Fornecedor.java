package br.com.kvmsystem.orcamix.domain.fornecedor;

import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.util.Objects;

/**
 * Fornecedor que recebe o link de cotação e o pedido pelo WhatsApp.
 *
 * <p>Nunca é apagado: sai de uso com {@link #desativar()}, para não quebrar a
 * referência do histórico de preços e dos pedidos antigos.
 */
public final class Fornecedor {

    private final FornecedorId id;
    private String nome;
    private String telefoneWhatsapp;
    private String email;
    private String observacoes;
    private boolean ativo;

    /** Reconstrói um fornecedor existente, com todos os campos. */
    public Fornecedor(FornecedorId id, String nome, String telefoneWhatsapp,
                      String email, String observacoes, boolean ativo) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.nome = Validacoes.exigirTexto(nome, "nome");
        this.telefoneWhatsapp = Validacoes.exigirTelefoneE164(telefoneWhatsapp, "telefoneWhatsapp");
        this.email = Validacoes.textoOpcional(email);
        this.observacoes = Validacoes.textoOpcional(observacoes);
        this.ativo = ativo;
    }

    /** Cadastra um fornecedor novo, ativo, com identidade gerada. */
    public static Fornecedor novo(String nome, String telefoneWhatsapp) {
        return new Fornecedor(FornecedorId.novo(), nome, telefoneWhatsapp, null, null, true);
    }

    public void alterarNome(String nome) {
        this.nome = Validacoes.exigirTexto(nome, "nome");
    }

    public void alterarTelefoneWhatsapp(String telefoneWhatsapp) {
        this.telefoneWhatsapp = Validacoes.exigirTelefoneE164(telefoneWhatsapp, "telefoneWhatsapp");
    }

    public void alterarEmail(String email) {
        this.email = Validacoes.textoOpcional(email);
    }

    public void alterarObservacoes(String observacoes) {
        this.observacoes = Validacoes.textoOpcional(observacoes);
    }

    public void desativar() {
        this.ativo = false;
    }

    public void reativar() {
        this.ativo = true;
    }

    public FornecedorId id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    public String telefoneWhatsapp() {
        return telefoneWhatsapp;
    }

    public String email() {
        return email;
    }

    public String observacoes() {
        return observacoes;
    }

    public boolean ativo() {
        return ativo;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Fornecedor outro && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Fornecedor[" + nome + ", id=" + id + "]";
    }
}
