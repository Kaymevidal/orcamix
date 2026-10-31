package br.com.kvmsystem.orcamix.domain.plataforma;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * O que um fornecedor vende e por quanto.
 *
 * <p>A regra que importa aqui é uma só: qual preço vale hoje. A promoção vence
 * o preço de tabela quando está no período <b>e</b> a quantidade alcança a
 * mínima dela. Fora disso, vale a tabela — nunca os dois ao mesmo tempo, e
 * nunca um preço promocional em quantidade que não dá direito a ele.
 *
 * <p>Item marcado como indisponível fica no catálogo e some da comparação: o
 * fornecedor não perde o cadastro por ter faltado uma semana.
 */
public final class Catalogo {

    private final ContaDeFornecedorId fornecedor;
    private final List<ItemDeCatalogo> itens;
    private final List<Promocao> promocoes;

    public Catalogo(ContaDeFornecedorId fornecedor, List<ItemDeCatalogo> itens,
                    List<Promocao> promocoes) {
        this.fornecedor = Objects.requireNonNull(fornecedor, "fornecedor é obrigatório");
        this.itens = new ArrayList<>(itens == null ? List.of() : itens);
        this.promocoes = new ArrayList<>(promocoes == null ? List.of() : promocoes);
    }

    public static Catalogo vazio(ContaDeFornecedorId fornecedor) {
        return new Catalogo(fornecedor, List.of(), List.of());
    }

    /**
     * O preço que vale para esta quantidade, neste dia. Vazio quando o
     * fornecedor não tem o produto ou marcou como indisponível.
     */
    public Optional<PrecoVigente> precoVigente(String produto, BigDecimal quantidade, LocalDate dia) {
        Objects.requireNonNull(dia, "dia é obrigatório");
        Optional<ItemDeCatalogo> encontrado = item(produto);
        if (encontrado.isEmpty() || !encontrado.get().disponivel()) {
            return Optional.empty();
        }
        ItemDeCatalogo item = encontrado.get();
        return Optional.of(promocaoValidaPara(produto, quantidade, dia)
                .map(promocao -> PrecoVigente.dePromocao(item, promocao))
                .orElseGet(() -> PrecoVigente.deTabela(item)));
    }

    /** A promoção mais barata que vale para esta quantidade, neste dia. */
    private Optional<Promocao> promocaoValidaPara(String produto, BigDecimal quantidade, LocalDate dia) {
        return promocoes.stream()
                .filter(p -> mesmoProduto(p.produto(), produto))
                .filter(p -> p.vigenteEm(dia))
                .filter(p -> p.valePara(quantidade))
                .min((a, b) -> a.preco().compareTo(b.preco()));
    }

    public Optional<ItemDeCatalogo> item(String produto) {
        return itens.stream().filter(i -> mesmoProduto(i.produto(), produto)).findFirst();
    }

    /** Publica ou atualiza o preço de um produto. */
    public void publicar(ItemDeCatalogo item) {
        Objects.requireNonNull(item, "item é obrigatório");
        itens.removeIf(existente -> mesmoProduto(existente.produto(), item.produto()));
        itens.add(item);
    }

    public void adicionar(Promocao promocao) {
        promocoes.add(Objects.requireNonNull(promocao, "promoção é obrigatória"));
    }

    /** Promoções que o restaurante vê hoje, da mais barata para a mais cara. */
    public List<Promocao> promocoesVigentesEm(LocalDate dia) {
        return promocoes.stream().filter(p -> p.vigenteEm(dia)).toList();
    }

    public List<ItemDeCatalogo> disponiveis() {
        return itens.stream().filter(ItemDeCatalogo::disponivel).toList();
    }

    public ContaDeFornecedorId fornecedor() {
        return fornecedor;
    }

    public List<ItemDeCatalogo> itens() {
        return Collections.unmodifiableList(itens);
    }

    public List<Promocao> promocoes() {
        return Collections.unmodifiableList(promocoes);
    }

    /** "Muçarela" e "muçarela " são o mesmo produto. Acento conta: é o nome que o fornecedor digitou. */
    private static boolean mesmoProduto(String um, String outro) {
        return um != null && outro != null
                && um.trim().toLowerCase(Locale.ROOT).equals(outro.trim().toLowerCase(Locale.ROOT));
    }
}
