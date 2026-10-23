package br.com.kvmsystem.orcamix.domain.estabelecimento;

import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * O restaurante que usa o OrçaFood — a conta. Todo item, fornecedor,
 * funcionário, contagem, cotação e pedido pertence a um estabelecimento, e um
 * estabelecimento nunca vê dado de outro.
 *
 * @param fuso em que "hoje" e os prazos são contados para este restaurante
 */
public final class Estabelecimento {

    private final EstabelecimentoId id;
    private String nome;
    private final ZoneId fuso;

    /** Reconstrói um estabelecimento existente. */
    public Estabelecimento(EstabelecimentoId id, String nome, ZoneId fuso) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.nome = Validacoes.exigirTexto(nome, "nome");
        this.fuso = Objects.requireNonNull(fuso, "fuso é obrigatório");
    }

    public static Estabelecimento novo(String nome, ZoneId fuso) {
        return new Estabelecimento(EstabelecimentoId.novo(), nome, fuso);
    }

    public void alterarNome(String nome) {
        this.nome = Validacoes.exigirTexto(nome, "nome");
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
