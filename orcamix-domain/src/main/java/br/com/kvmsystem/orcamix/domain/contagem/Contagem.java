package br.com.kvmsystem.orcamix.domain.contagem;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A contagem de estoque da semana. O responsável lança quantidades direto ou
 * divide os itens em listas, uma por funcionário, que contam pelo celular e
 * mandam de volta para ele revisar. Fica aberta até ele fechar; fechada, não muda mais.
 *
 * <p>Regras:
 * <ul>
 *   <li>cada item vai para no máximo uma lista na mesma contagem — nunca duas
 *       quantidades diferentes para o mesmo item;</li>
 *   <li>quantidade de funcionário só entra na contagem quando o responsável aceita;</li>
 *   <li>não fecha com lista esperando revisão: seria jogar fora uma contagem já feita;</li>
 *   <li>item sem quantidade não foi contado — e não entra na cotação.</li>
 * </ul>
 */
public final class Contagem {

    private final ContagemId id;
    private final LocalDate data;
    private final String responsavel;
    private StatusContagem status;
    private final Map<ItemId, BigDecimal> quantidades;
    private final Map<ListaDeContagemId, ListaDeContagem> listas;

    /** Reconstrói uma contagem existente, com as quantidades e as listas. */
    public Contagem(ContagemId id, LocalDate data, String responsavel, StatusContagem status,
                    Map<ItemId, BigDecimal> quantidades, List<ListaDeContagem> listas) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.data = Objects.requireNonNull(data, "data é obrigatória");
        this.responsavel = Validacoes.textoOpcional(responsavel);
        this.status = Objects.requireNonNull(status, "status é obrigatório");
        this.quantidades = new LinkedHashMap<>();
        quantidades.forEach((item, quantidade) -> this.quantidades.put(
                Objects.requireNonNull(item, "item da contagem é obrigatório"),
                Validacoes.exigirNaoNegativo(quantidade, "quantidade contada")));
        this.listas = new LinkedHashMap<>();
        Map<ItemId, ListaDeContagemId> donoDoItem = new HashMap<>();
        for (ListaDeContagem lista : listas) {
            for (ItemId item : lista.itens()) {
                if (donoDoItem.putIfAbsent(item, lista.id()) != null) {
                    throw new IllegalArgumentException("item " + item + " está em duas listas da contagem " + id);
                }
            }
            if (this.listas.put(lista.id(), lista) != null) {
                throw new IllegalArgumentException("lista " + lista.id() + " repetida na contagem " + id);
            }
        }
    }

    public static Contagem abrir(LocalDate data, String responsavel) {
        return new Contagem(ContagemId.novo(), data, responsavel, StatusContagem.ABERTA, Map.of(), List.of());
    }

    /** Lança a quantidade contada de um item. Contar de novo substitui a anterior. Zero é contagem válida. */
    public void registrar(ItemId item, BigDecimal quantidade) {
        exigirAberta();
        Objects.requireNonNull(item, "item é obrigatório");
        quantidades.put(item, Validacoes.exigirNaoNegativo(quantidade, "quantidade contada"));
    }

    /** Desfaz a contagem de um item lançado por engano: ele volta a ser "não contado". */
    public void desfazer(ItemId item) {
        exigirAberta();
        quantidades.remove(item);
    }

    /**
     * Manda uma lista de itens para um funcionário contar.
     *
     * @param token o que vai no link do funcionário
     * @throws IllegalArgumentException se algum item já está em outra lista desta contagem
     */
    public ListaDeContagem enviarLista(FuncionarioId funcionario, List<ItemId> itens, String token) {
        exigirAberta();
        List<ItemId> repetidos = itensEmOutraLista(itens);
        if (!repetidos.isEmpty()) {
            throw new IllegalArgumentException("itens já estão em outra lista: " + repetidos);
        }
        ListaDeContagem lista = ListaDeContagem.nova(funcionario, token, itens);
        listas.put(lista.id(), lista);
        return lista;
    }

    /** Dos itens informados, os que já estão em alguma lista desta contagem. */
    public List<ItemId> itensEmOutraLista(List<ItemId> itens) {
        return itens.stream()
                .filter(item -> listas.values().stream().anyMatch(lista -> lista.itens().contains(item)))
                .toList();
    }

    /** O funcionário enviou as quantidades pelo link. */
    public void receberLista(String token, Map<ItemId, BigDecimal> quantidadesInformadas, Instant quando) {
        exigirAberta();
        listaPorToken(token)
                .orElseThrow(() -> new IllegalArgumentException("nenhuma lista com este token na contagem " + id))
                .receber(quantidadesInformadas, quando);
    }

    /** O responsável aceitou a lista: as quantidades dela entram na contagem, por cima do que houver. */
    public void aceitarLista(ListaDeContagemId lista) {
        exigirAberta();
        exigirLista(lista).aceitar().forEach(quantidades::put);
    }

    /**
     * O responsável pede ao funcionário para contar de novo: a lista volta
     * vazia com um link novo, e o antigo deixa de valer.
     */
    public ListaDeContagem pedirRecontagem(ListaDeContagemId lista, String novoToken) {
        exigirAberta();
        ListaDeContagem encontrada = exigirLista(lista);
        encontrada.pedirRecontagem(novoToken);
        return encontrada;
    }

    /**
     * Encerra a contagem. Lista que o funcionário nunca enviou não impede: os
     * itens dela ficam sem contagem.
     *
     * @throws IllegalStateException se há lista recebida esperando revisão
     */
    public void fechar() {
        exigirAberta();
        if (listas.values().stream().anyMatch(ListaDeContagem::aguardandoRevisao)) {
            throw new IllegalStateException("contagem " + id + " tem lista esperando revisão");
        }
        status = StatusContagem.FECHADA;
    }

    /**
     * Volta a contagem fechada para aberta, com tudo o que já foi contado — para
     * corrigir um número antes de cotar. Quem decide se ainda pode (sem cotação
     * em cima dela) é o caso de uso. Lista que o funcionário ainda não enviou
     * volta a aceitar o envio.
     */
    public void reabrir() {
        if (status != StatusContagem.FECHADA) {
            throw new IllegalStateException("contagem " + id + " não está fechada");
        }
        status = StatusContagem.ABERTA;
    }

    private void exigirAberta() {
        if (status != StatusContagem.ABERTA) {
            throw new IllegalStateException("contagem " + id + " já está fechada");
        }
    }

    private ListaDeContagem exigirLista(ListaDeContagemId lista) {
        ListaDeContagem encontrada = listas.get(lista);
        if (encontrada == null) {
            throw new IllegalArgumentException("lista " + lista + " não está na contagem " + id);
        }
        return encontrada;
    }

    public Optional<BigDecimal> quantidadeContada(ItemId item) {
        return Optional.ofNullable(quantidades.get(item));
    }

    /** Quantidade contada por item, na ordem em que foram lançadas. */
    public Map<ItemId, BigDecimal> estoqueContado() {
        return Collections.unmodifiableMap(quantidades);
    }

    public List<ListaDeContagem> listas() {
        return List.copyOf(listas.values());
    }

    public Optional<ListaDeContagem> lista(ListaDeContagemId lista) {
        return Optional.ofNullable(listas.get(lista));
    }

    public Optional<ListaDeContagem> listaPorToken(String token) {
        return listas.values().stream().filter(lista -> lista.token().equals(token)).findFirst();
    }

    public boolean aberta() {
        return status == StatusContagem.ABERTA;
    }

    public ContagemId id() {
        return id;
    }

    public LocalDate data() {
        return data;
    }

    public String responsavel() {
        return responsavel;
    }

    public StatusContagem status() {
        return status;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Contagem outra && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
