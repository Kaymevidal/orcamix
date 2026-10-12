package br.com.kvmsystem.orcamix.domain.contagem;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Os itens que o responsável mandou um funcionário contar, e o que ele informou.
 *
 * <p>O link (o token) serve para <b>um envio só</b>: o funcionário abre, conta e
 * envia, e o link fecha — ele não volta a ver os itens nem as quantidades. Os
 * números ficam só com o restaurante. Se o responsável pedir recontagem, sai um
 * link novo e o antigo deixa de valer.
 *
 * <p>Ciclo: ENVIADA → RECEBIDA → ACEITA, com RECEBIDA → ENVIADA (link novo)
 * quando o responsável pede recontagem.
 */
public final class ListaDeContagem {

    private final ListaDeContagemId id;
    private final FuncionarioId funcionario;
    private String token;
    private final List<ItemId> itens;
    private StatusListaDeContagem status;
    private final Map<ItemId, BigDecimal> quantidadesInformadas;
    private Instant recebidaEm;

    /** Reconstrói uma lista existente. */
    public ListaDeContagem(ListaDeContagemId id, FuncionarioId funcionario, String token, List<ItemId> itens,
                           StatusListaDeContagem status, Map<ItemId, BigDecimal> quantidadesInformadas,
                           Instant recebidaEm) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.funcionario = Objects.requireNonNull(funcionario, "funcionario é obrigatório");
        this.token = Validacoes.exigirTexto(token, "token");
        Set<ItemId> distintos = new LinkedHashSet<>(itens);
        if (distintos.isEmpty()) {
            throw new IllegalArgumentException("lista de contagem sem itens");
        }
        if (distintos.size() != itens.size()) {
            throw new IllegalArgumentException("item repetido na lista de contagem");
        }
        this.itens = List.copyOf(itens);
        this.status = Objects.requireNonNull(status, "status é obrigatório");
        this.quantidadesInformadas = new LinkedHashMap<>();
        guardar(quantidadesInformadas);
        this.recebidaEm = recebidaEm;
    }

    static ListaDeContagem nova(FuncionarioId funcionario, String token, List<ItemId> itens) {
        return new ListaDeContagem(ListaDeContagemId.novo(), funcionario, token, itens,
                StatusListaDeContagem.ENVIADA, Map.of(), null);
    }

    /**
     * O funcionário enviou as quantidades. Depois disso o link fecha: não aceita
     * outro envio. Item que ele deixou em branco fica sem contagem.
     */
    void receber(Map<ItemId, BigDecimal> quantidades, Instant quando) {
        if (!aceitaEnvio()) {
            throw new IllegalStateException("lista " + id + " não aceita envio (" + status + ")");
        }
        Objects.requireNonNull(quando, "quando é obrigatório");
        guardar(quantidades);
        recebidaEm = quando;
        status = StatusListaDeContagem.RECEBIDA;
    }

    private void guardar(Map<ItemId, BigDecimal> quantidades) {
        quantidades.forEach((item, quantidade) -> {
            if (!itens.contains(item)) {
                throw new IllegalArgumentException("item " + item + " não está na lista " + id);
            }
            quantidadesInformadas.put(item, Validacoes.exigirNaoNegativo(quantidade, "quantidade contada"));
        });
    }

    /**
     * O responsável pede para contar de novo. A lista volta vazia, com um link
     * novo; o antigo deixa de valer.
     */
    void pedirRecontagem(String novoToken) {
        exigirRecebida();
        token = Validacoes.exigirTexto(novoToken, "token");
        quantidadesInformadas.clear();
        recebidaEm = null;
        status = StatusListaDeContagem.ENVIADA;
    }

    /** O responsável aceitou. Devolve as quantidades que entram na contagem. */
    Map<ItemId, BigDecimal> aceitar() {
        exigirRecebida();
        status = StatusListaDeContagem.ACEITA;
        return quantidadesInformadas();
    }

    private void exigirRecebida() {
        if (status != StatusListaDeContagem.RECEBIDA) {
            throw new IllegalStateException("lista " + id + " não está esperando revisão (" + status + ")");
        }
    }

    public boolean aguardandoRevisao() {
        return status == StatusListaDeContagem.RECEBIDA;
    }

    /** O link ainda está aberto: o funcionário não enviou. */
    public boolean aceitaEnvio() {
        return status == StatusListaDeContagem.ENVIADA;
    }

    /** Itens que o funcionário deixou em branco. */
    public List<ItemId> itensSemQuantidade() {
        return itens.stream().filter(item -> !quantidadesInformadas.containsKey(item)).toList();
    }

    public ListaDeContagemId id() {
        return id;
    }

    public FuncionarioId funcionario() {
        return funcionario;
    }

    public String token() {
        return token;
    }

    public List<ItemId> itens() {
        return itens;
    }

    public StatusListaDeContagem status() {
        return status;
    }

    public Map<ItemId, BigDecimal> quantidadesInformadas() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(quantidadesInformadas));
    }

    public Optional<Instant> recebidaEm() {
        return Optional.ofNullable(recebidaEm);
    }
}
