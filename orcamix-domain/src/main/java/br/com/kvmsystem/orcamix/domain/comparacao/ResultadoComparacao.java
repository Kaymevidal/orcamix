package br.com.kvmsystem.orcamix.domain.comparacao;

import br.com.kvmsystem.orcamix.domain.Dinheiro;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * O painel de comparação da rodada: a escolha de cada item, quanto a compra
 * vai custar no total e por fornecedor, e quanto as trocas do usuário custam.
 *
 * <p>Guarda duas escolhas por item: a <b>sugestão</b>, que o algoritmo fez e
 * nunca muda, e a <b>escolha atual</b>, que o usuário pode trocar. A diferença
 * entre as duas é o preço de escolher por qualidade, prazo ou relacionamento.
 *
 * <p>Imutável. {@link #sobrescrever} devolve um resultado novo.
 */
public final class ResultadoComparacao {

    /** Na ordem em que os itens apareceram nas ofertas. */
    private final Map<ItemId, List<OfertaItem>> ofertasPorItem;
    private final Map<ItemId, Escolha> sugestoes;
    private final Map<ItemId, Escolha> escolhas;

    ResultadoComparacao(Map<ItemId, List<OfertaItem>> ofertasPorItem, Map<ItemId, Escolha> sugestoes) {
        this(ofertasPorItem, sugestoes, sugestoes);
    }

    private ResultadoComparacao(Map<ItemId, List<OfertaItem>> ofertasPorItem,
                                Map<ItemId, Escolha> sugestoes, Map<ItemId, Escolha> escolhas) {
        Map<ItemId, List<OfertaItem>> ofertasCopia = new LinkedHashMap<>();
        ofertasPorItem.forEach((item, lista) -> ofertasCopia.put(item, List.copyOf(lista)));
        this.ofertasPorItem = Collections.unmodifiableMap(ofertasCopia);
        this.sugestoes = naOrdemDosItens(sugestoes);
        this.escolhas = naOrdemDosItens(escolhas);
    }

    private Map<ItemId, Escolha> naOrdemDosItens(Map<ItemId, Escolha> porItem) {
        Map<ItemId, Escolha> ordenado = new LinkedHashMap<>();
        for (ItemId item : ofertasPorItem.keySet()) {
            Escolha escolha = porItem.get(item);
            if (escolha != null) {
                ordenado.put(item, escolha);
            }
        }
        return Collections.unmodifiableMap(ordenado);
    }

    /** Escolhas atuais na ordem dos itens. Itens sem oferta não aparecem aqui. */
    public List<Escolha> escolhas() {
        return List.copyOf(escolhas.values());
    }

    public Optional<Escolha> escolha(ItemId item) {
        return Optional.ofNullable(escolhas.get(item));
    }

    /** O que o algoritmo escolheu para o item, antes de qualquer troca. */
    public Optional<Escolha> sugestao(ItemId item) {
        return Optional.ofNullable(sugestoes.get(item));
    }

    /** Itens em que nenhum fornecedor cotou e não há último preço praticado. */
    public List<ItemId> itensSemOferta() {
        return ofertasPorItem.keySet().stream()
                .filter(item -> !escolhas.containsKey(item))
                .toList();
    }

    public List<OfertaItem> ofertas(ItemId item) {
        return ofertasPorItem.getOrDefault(item, List.of());
    }

    /**
     * Quanto a escolha atual do item custa a mais (positivo) ou a menos
     * (negativo) que a sugestão. Zero se não houve troca.
     *
     * <p>Compara o total da linha, não o preço unitário: se o fornecedor trocado
     * vende em embalagem diferente, a quantidade muda e isso entra na conta.
     */
    public BigDecimal diferencaParaSugestao(ItemId item) {
        Escolha escolha = escolhas.get(item);
        if (escolha == null) {
            return Dinheiro.ZERO;
        }
        return escolha.total().subtract(sugestoes.get(item).total());
    }

    /**
     * Avisa quando a escolha do item, feita pelo menor preço por unidade, não é
     * a mais barata no total da linha. Só compara ofertas da mesma origem
     * (cotado com cotado, estimado com estimado), como a própria escolha.
     * Escolha manual não gera aviso: o usuário já decidiu olhando os números.
     */
    public Optional<EconomiaNoTotal> economiaNoTotal(ItemId item) {
        Escolha escolha = escolhas.get(item);
        if (escolha == null || escolha.manual()) {
            return Optional.empty();
        }
        SituacaoOferta mesmaOrigem = escolha.origem() == OrigemPreco.COTADO
                ? SituacaoOferta.COTADA
                : SituacaoOferta.SEM_RESPOSTA;
        OfertaItem alternativa = null;
        BigDecimal menorTotal = escolha.total();
        for (OfertaItem oferta : ofertas(item)) {
            if (oferta.situacao() != mesmaOrigem || !oferta.temPreco()) {
                continue;
            }
            BigDecimal total = oferta.total().orElseThrow();
            if (total.compareTo(menorTotal) < 0) {
                alternativa = oferta;
                menorTotal = total;
            }
        }
        return alternativa == null ? Optional.empty() : Optional.of(new EconomiaNoTotal(escolha, alternativa));
    }

    /** Todos os avisos de {@link #economiaNoTotal}, na ordem dos itens. */
    public List<EconomiaNoTotal> economiasNoTotal() {
        return escolhas.keySet().stream()
                .map(this::economiaNoTotal)
                .flatMap(Optional::stream)
                .toList();
    }

    /** Quanto a compra inteira custa com as escolhas atuais. */
    public ResumoCompra resumo() {
        int trocados = (int) escolhas.values().stream().filter(this::foiTrocada).count();
        boolean contemEstimativa = escolhas.values().stream().anyMatch(Escolha::estimada);
        return new ResumoCompra(somar(escolhas.values()), somar(sugestoes.values()),
                escolhas.size(), trocados, itensSemOferta().size(), contemEstimativa);
    }

    private boolean foiTrocada(Escolha escolha) {
        return !escolha.fornecedor().equals(sugestoes.get(escolha.item()).fornecedor());
    }

    private static BigDecimal somar(Collection<Escolha> escolhas) {
        return escolhas.stream().map(Escolha::total).reduce(Dinheiro.ZERO, BigDecimal::add);
    }

    /**
     * Os números de cada fornecedor da rodada: o total da resposta dele e o
     * total do pedido que vai para ele. Inclui quem não respondeu nada, na
     * ordem em que cada fornecedor aparece nas ofertas.
     */
    public List<ResumoFornecedor> resumoPorFornecedor() {
        Map<FornecedorId, Acumulador> porFornecedor = new LinkedHashMap<>();

        for (List<OfertaItem> ofertasDoItem : ofertasPorItem.values()) {
            BigDecimal melhorPrecoCotado = ofertasDoItem.stream()
                    .filter(o -> o.situacao() == SituacaoOferta.COTADA)
                    .map(OfertaItem::precoUnitario)
                    .min(BigDecimal::compareTo)
                    .orElse(null);
            for (OfertaItem oferta : ofertasDoItem) {
                Acumulador a = porFornecedor.computeIfAbsent(oferta.fornecedor(), f -> new Acumulador());
                switch (oferta.situacao()) {
                    case COTADA -> {
                        a.itensCotados++;
                        BigDecimal linha = Dinheiro.linha(oferta.precoUnitario(), oferta.quantidade());
                        BigDecimal linhaMelhorPreco = Dinheiro.linha(melhorPrecoCotado, oferta.quantidade());
                        a.totalCotado = a.totalCotado.add(linha);
                        a.acimaDoMelhorPreco = a.acimaDoMelhorPreco.add(linha.subtract(linhaMelhorPreco));
                    }
                    case INDISPONIVEL -> a.itensIndisponiveis++;
                    case SEM_RESPOSTA -> a.itensSemResposta++;
                }
            }
        }

        for (Escolha escolha : escolhas.values()) {
            Acumulador a = porFornecedor.get(escolha.fornecedor());
            a.itensEscolhidos++;
            a.totalEscolhido = a.totalEscolhido.add(escolha.total());
            a.escolhidoContemEstimativa |= escolha.estimada();
        }

        List<ResumoFornecedor> resumos = new ArrayList<>();
        porFornecedor.forEach((fornecedor, a) -> resumos.add(new ResumoFornecedor(fornecedor,
                a.totalCotado, a.itensCotados, a.itensIndisponiveis, a.itensSemResposta, a.acimaDoMelhorPreco,
                a.totalEscolhido, a.itensEscolhidos, a.escolhidoContemEstimativa)));
        return List.copyOf(resumos);
    }

    public Optional<ResumoFornecedor> resumoDoFornecedor(FornecedorId fornecedor) {
        return resumoPorFornecedor().stream().filter(r -> r.fornecedor().equals(fornecedor)).findFirst();
    }

    private static final class Acumulador {
        BigDecimal totalCotado = Dinheiro.ZERO;
        int itensCotados;
        int itensIndisponiveis;
        int itensSemResposta;
        BigDecimal acimaDoMelhorPreco = Dinheiro.ZERO;
        BigDecimal totalEscolhido = Dinheiro.ZERO;
        int itensEscolhidos;
        boolean escolhidoContemEstimativa;
    }

    /**
     * O usuário troca o fornecedor de um item. Prazo, qualidade e relacionamento
     * não estão na tabela de preço, então qualquer oferta com preço vale —
     * inclusive uma estimada, que continua marcada como estimada. Escolher de
     * novo o fornecedor sugerido desfaz a troca.
     *
     * @throws IllegalArgumentException se o fornecedor não tem oferta com preço para o item
     */
    public ResultadoComparacao sobrescrever(ItemId item, FornecedorId fornecedor) {
        OfertaItem oferta = ofertaComPreco(item, fornecedor)
                .orElseThrow(() -> new IllegalArgumentException(
                        "fornecedor " + fornecedor + " não tem oferta com preço para o item " + item));
        Escolha sugerida = sugestoes.get(item);
        Escolha nova = sugerida.fornecedor().equals(fornecedor) ? sugerida : Escolha.de(oferta, true);

        Map<ItemId, Escolha> novas = new LinkedHashMap<>(escolhas);
        novas.put(item, nova);
        return new ResultadoComparacao(ofertasPorItem, sugestoes, novas);
    }

    /** Se {@link #sobrescrever} aceita este fornecedor para o item. */
    public boolean podeSobrescrever(ItemId item, FornecedorId fornecedor) {
        return ofertaComPreco(item, fornecedor).isPresent();
    }

    private Optional<OfertaItem> ofertaComPreco(ItemId item, FornecedorId fornecedor) {
        return ofertas(item).stream()
                .filter(o -> o.fornecedor().equals(fornecedor) && o.temPreco())
                .findFirst();
    }
}
