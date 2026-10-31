package br.com.kvmsystem.orcamix.domain.estabelecimento;

import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;

/**
 * O restaurante que usa o OrçaFood — a conta. Todo item, fornecedor,
 * funcionário, contagem, cotação e pedido pertence a um estabelecimento, e um
 * estabelecimento nunca vê dado de outro.
 *
 * <p>A cidade é opcional: ela só existe porque o restaurante precisa descobrir
 * quais fornecedores da plataforma entregam onde ele está. Conta criada antes
 * disso fica sem cidade, e a vitrine pede a cidade antes de listar.
 *
 * @param fuso em que "hoje" e os prazos são contados para este restaurante
 */
public final class Estabelecimento {

    private final EstabelecimentoId id;
    private String nome;
    private final ZoneId fuso;
    private Cidade cidade;

    /** Reconstrói um estabelecimento existente, ainda sem cidade declarada. */
    public Estabelecimento(EstabelecimentoId id, String nome, ZoneId fuso) {
        this(id, nome, fuso, null);
    }

    /** Reconstrói um estabelecimento existente. {@code cidade} pode ser nula. */
    public Estabelecimento(EstabelecimentoId id, String nome, ZoneId fuso, Cidade cidade) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.nome = Validacoes.exigirTexto(nome, "nome");
        this.fuso = Objects.requireNonNull(fuso, "fuso é obrigatório");
        this.cidade = cidade;
    }

    public static Estabelecimento novo(String nome, ZoneId fuso) {
        return new Estabelecimento(EstabelecimentoId.novo(), nome, fuso);
    }

    public void alterarNome(String nome) {
        this.nome = Validacoes.exigirTexto(nome, "nome");
    }

    public void alterarCidade(Cidade cidade) {
        this.cidade = Objects.requireNonNull(cidade, "cidade é obrigatória");
    }

    /** A data de hoje no fuso do restaurante. */
    public LocalDate hoje(Instant agora) {
        return LocalDate.ofInstant(agora, fuso);
    }

    public EstabelecimentoId id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    public ZoneId fuso() {
        return fuso;
    }

    /** Vazia enquanto o restaurante não declarar onde fica. */
    public Optional<Cidade> cidade() {
        return Optional.ofNullable(cidade);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Estabelecimento outro && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Estabelecimento[" + nome + ", id=" + id + "]";
    }
}
