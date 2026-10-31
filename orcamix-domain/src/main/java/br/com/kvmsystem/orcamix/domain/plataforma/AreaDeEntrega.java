package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.Cidade;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Onde o fornecedor entrega: a cidade dele, um raio em quilômetros e a lista
 * de cidades que esse raio alcança.
 *
 * <p>O domínio não calcula distância de propósito. Converter "80 km a partir de
 * Itapetininga" em uma lista de cidades exige a tabela de municípios com
 * coordenadas, que é dado de infraestrutura — e distância em linha reta não é
 * a mesma coisa que estrada. A lista entra pronta, e o fornecedor pode incluir
 * ou tirar cidade na mão: é ele quem sabe onde o caminhão dele vai.
 *
 * <p>A cidade-base sempre é atendida. Fornecedor que não entrega na própria
 * cidade não existe, e deixar isso implícito evita a área vazia por engano.
 */
public final class AreaDeEntrega {

    private final Cidade cidadeBase;
    private final int raioEmQuilometros;
    private final Set<Cidade> cidadesAtendidas;

    public AreaDeEntrega(Cidade cidadeBase, int raioEmQuilometros, Set<Cidade> cidadesAtendidas) {
        this.cidadeBase = Objects.requireNonNull(cidadeBase, "cidadeBase é obrigatória");
        if (raioEmQuilometros < 0) {
            throw new IllegalArgumentException("raio de entrega não pode ser negativo");
        }
        this.raioEmQuilometros = raioEmQuilometros;
        Set<Cidade> todas = new LinkedHashSet<>();
        todas.add(cidadeBase);
        if (cidadesAtendidas != null) {
            cidadesAtendidas.stream().filter(Objects::nonNull).forEach(todas::add);
        }
        this.cidadesAtendidas = todas;
    }

    /** Área que atende só a própria cidade: o começo de todo fornecedor novo. */
    public static AreaDeEntrega apenasNaPropriaCidade(Cidade cidade) {
        return new AreaDeEntrega(cidade, 0, Set.of());
    }

    public boolean atende(Cidade cidade) {
        return cidade != null && cidadesAtendidas.contains(cidade);
    }

    public AreaDeEntrega incluindo(Cidade cidade) {
        Set<Cidade> novas = new LinkedHashSet<>(cidadesAtendidas);
        novas.add(Objects.requireNonNull(cidade, "cidade é obrigatória"));
        return new AreaDeEntrega(cidadeBase, raioEmQuilometros, novas);
    }

    /** Remove uma cidade do alcance. A cidade-base não sai. */
    public AreaDeEntrega sem(Cidade cidade) {
        if (cidadeBase.mesmaQue(cidade)) {
            return this;
        }
        Set<Cidade> novas = new LinkedHashSet<>(cidadesAtendidas);
        novas.remove(cidade);
        return new AreaDeEntrega(cidadeBase, raioEmQuilometros, novas);
    }

    public AreaDeEntrega comRaio(int raio, Set<Cidade> alcancadas) {
        return new AreaDeEntrega(cidadeBase, raio, alcancadas);
    }

    public Cidade cidadeBase() {
        return cidadeBase;
    }

    public int raioEmQuilometros() {
        return raioEmQuilometros;
    }

    public Set<Cidade> cidadesAtendidas() {
        return Collections.unmodifiableSet(cidadesAtendidas);
    }

    public int quantidadeDeCidades() {
        return cidadesAtendidas.size();
    }
}
