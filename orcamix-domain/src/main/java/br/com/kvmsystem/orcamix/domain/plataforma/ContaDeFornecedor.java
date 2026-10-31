package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.util.Objects;

/**
 * Fornecedor cadastrado no OrçaFood, com conta própria.
 *
 * <p>É uma raiz ao lado do estabelecimento, não dentro dele: o catálogo é do
 * fornecedor e os restaurantes o enxergam. Quem cria a conta é a KVM, e o
 * acesso segue o formato do restaurante — CNPJ, e-mail, código e senha.
 *
 * <p>Nunca é apagada: sai de uso com {@link #desativar()}, senão os pedidos
 * antigos e o histórico de preço ficam apontando para o vazio.
 */
public final class ContaDeFornecedor {

    private final ContaDeFornecedorId id;
    private final String cnpj;
    private String razaoSocial;
    private String nomeFantasia;
    private String email;
    private String telefoneWhatsapp;
    private AreaDeEntrega area;
    private boolean ativo;

    public ContaDeFornecedor(ContaDeFornecedorId id, String cnpj, String razaoSocial,
                             String nomeFantasia, String email, String telefoneWhatsapp,
                             AreaDeEntrega area, boolean ativo) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.cnpj = exigirCnpj(cnpj);
        this.razaoSocial = Validacoes.exigirTexto(razaoSocial, "razaoSocial");
        this.nomeFantasia = Validacoes.textoOpcional(nomeFantasia);
        this.email = Validacoes.exigirEmail(email, "email");
        this.telefoneWhatsapp = Validacoes.exigirTelefoneE164(telefoneWhatsapp, "telefoneWhatsapp");
        this.area = Objects.requireNonNull(area, "área de entrega é obrigatória");
        this.ativo = ativo;
    }

    /** Conta nova, ativa, atendendo por enquanto só a própria cidade. */
    public static ContaDeFornecedor nova(String cnpj, String razaoSocial, String email,
                                         String telefoneWhatsapp, Cidade cidade) {
        return new ContaDeFornecedor(ContaDeFornecedorId.novo(), cnpj, razaoSocial, null,
                email, telefoneWhatsapp, AreaDeEntrega.apenasNaPropriaCidade(cidade), true);
    }

    /** O fornecedor aparece para o restaurante daquela cidade? */
    public boolean atende(Cidade cidade) {
        return ativo && area.atende(cidade);
    }

    public void alterarArea(AreaDeEntrega area) {
        this.area = Objects.requireNonNull(area, "área de entrega é obrigatória");
    }

    public void alterarRazaoSocial(String razaoSocial) {
        this.razaoSocial = Validacoes.exigirTexto(razaoSocial, "razaoSocial");
    }

    public void alterarNomeFantasia(String nomeFantasia) {
        this.nomeFantasia = Validacoes.textoOpcional(nomeFantasia);
    }

    public void alterarEmail(String email) {
        this.email = Validacoes.exigirEmail(email, "email");
    }

    public void alterarTelefoneWhatsapp(String telefone) {
        this.telefoneWhatsapp = Validacoes.exigirTelefoneE164(telefone, "telefoneWhatsapp");
    }

    public void desativar() {
        this.ativo = false;
    }

    public void reativar() {
        this.ativo = true;
    }

    /** Nome que o restaurante lê: o fantasia quando existe, senão a razão social. */
    public String nomeVisivel() {
        return nomeFantasia == null || nomeFantasia.isBlank() ? razaoSocial : nomeFantasia;
    }

    private static String exigirCnpj(String cnpj) {
        String somenteDigitos = Validacoes.exigirTexto(cnpj, "cnpj").replaceAll("\\D", "");
        if (somenteDigitos.length() != 14) {
            throw new IllegalArgumentException("cnpj deve ter 14 dígitos");
        }
        return somenteDigitos;
    }

    public ContaDeFornecedorId id() {
        return id;
    }

    public String cnpj() {
        return cnpj;
    }

    public String razaoSocial() {
        return razaoSocial;
    }

    public String nomeFantasia() {
        return nomeFantasia;
    }

    public String email() {
        return email;
    }

    public String telefoneWhatsapp() {
        return telefoneWhatsapp;
    }

    public AreaDeEntrega area() {
        return area;
    }

    public boolean ativo() {
        return ativo;
    }
}
