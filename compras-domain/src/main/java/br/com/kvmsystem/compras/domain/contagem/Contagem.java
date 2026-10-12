package br.com.kvmsystem.compras.domain.contagem;

import br.com.kvmsystem.compras.domain.Validacoes;
import br.com.kvmsystem.compras.domain.item.ItemId;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A contagem de estoque da semana: o usuário percorre a câmara fria e lança
 * quanto tem de cada item. Fica aberta até ele fechar; fechada, não muda mais.
 *
 * <p>Item sem linha aqui não foi contado — e não entra na cotação.
 */
public final class Contagem {

    private final ContagemId id;
    private final LocalDate data;
    private final String responsavel;
    private StatusContagem status;
    private final Map<ItemId, BigDecimal> quantidades;

    /** Reconstrói uma contagem existente, com todas as linhas. */
    public Contagem(ContagemId id, LocalDate data, String responsavel, StatusContagem status,
                    Map<ItemId, BigDecimal> quantidades) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.data = Objects.requireNonNull(data, "data é obrigatória");
        this.responsavel = Validacoes.textoOpcional(responsavel);
        this.status = Objects.requireNonNull(status, "status é obrigatório");
        this.quantidades = new LinkedHashMap<>();
        quantidades.forEach((item, quantidade) -> this.quantidades.put(
                Objects.requireNonNull(item, "item da contagem é obrigatório"),
                Validacoes.exigirNaoNegativo(quantidade, "quantidade contada")));
    }

    public static Contagem abrir(LocalDate data, String responsavel) {
        return new Contagem(ContagemId.novo(), data, responsavel, StatusContagem.ABERTA, Map.of());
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

    public void fechar() {
        exigirAberta();
        status = StatusContagem.FECHADA;
    }

    private void exigirAberta() {
        if (status != StatusContagem.ABERTA) {
            throw new IllegalStateException("contagem " + id + " já está fechada");
        }
    }

    public Optional<BigDecimal> quantidadeContada(ItemId item) {
        return Optional.ofNullable(quantidades.get(item));
    }

    /** Quantidade contada por item, na ordem em que foram lançadas. */
    public Map<ItemId, BigDecimal> estoqueContado() {
        return Collections.unmodifiableMap(quantidades);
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
