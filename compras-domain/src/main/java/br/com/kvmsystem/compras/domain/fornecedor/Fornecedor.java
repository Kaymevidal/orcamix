package br.com.kvmsystem.compras.domain.fornecedor;

import br.com.kvmsystem.compras.domain.Validacoes;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Fornecedor que recebe o link de cotação e o pedido pelo WhatsApp.
 *
 * <p>Nunca é apagado: sai de uso com {@link #desativar()}, para não quebrar a
 * referência do histórico de preços e dos pedidos antigos.
 */
public final class Fornecedor {

    /** E.164: "+", código do país e número, só dígitos. Ex.: +5515999998888. */
    private static final Pattern E164 = Pattern.compile("\\+[1-9]\\d{7,14}");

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
        this.telefoneWhatsapp = exigirE164(telefoneWhatsapp);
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
        this.telefoneWhatsapp = exigirE164(telefoneWhatsapp);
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

    private static String exigirE164(String telefone) {
        String valor = Validacoes.exigirTexto(telefone, "telefoneWhatsapp");
        if (!E164.matcher(valor).matches()) {
            throw new IllegalArgumentException(
                    "telefoneWhatsapp deve estar no formato E.164 (ex.: +5515999998888): " + valor);
        }
        return valor;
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
