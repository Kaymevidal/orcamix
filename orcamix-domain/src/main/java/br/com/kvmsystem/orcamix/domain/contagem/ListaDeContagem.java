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
 * O funcionário abre pelo link (o token), conta e envia; o responsável revisa e
 * aceita ou devolve para recontagem.
 *
 * <p>Ciclo: ENVIADA → RECEBIDA → ACEITA, com RECEBIDA → DEVOLVIDA → RECEBIDA
 * quando o responsável pede para contar de novo.
 */
public final class ListaDeContagem {

    private final ListaDeContagemId id;
    private final FuncionarioId funcionario;
    private final String token;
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
     * O funcionário enviou as quantidades. Pode enviar de novo enquanto o
     * responsável não aceitar: o envio novo substitui o anterior. Item que ele
     * deixou em branco fica sem contagem.
     */
    void receber(Map<ItemId, BigDecimal> quantidades, Instant quando) {
        if (status == StatusListaDeContagem.ACEITA) {
            throw new IllegalStateException("lista " + id + " já foi aceita");
        }
        Objects.requireNonNull(quando, "quando é obrigatório");
        quantidadesInformadas.clear();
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

    /** O responsável pede para contar de novo. O link volta a aceitar envio. */
    void devolver() {
        exigirRecebida();
        status = StatusListaDeContagem.DEVOLVIDA;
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

    /** O funcionário ainda pode enviar quantidades por este link. */
    public boolean aceitaEnvio() {
        return status != StatusListaDeContagem.ACEITA;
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
