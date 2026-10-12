package br.com.kvmsystem.orcamix.domain.cotacao;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.comparacao.OfertaItem;
import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

/**
 * Um item pedido a um fornecedor na rodada, e o que ele respondeu.
 * Preço nulo significa que ainda não respondeu (ou marcou indisponível).
 */
public final class CotacaoItem {

    private final ItemId item;
    private final BigDecimal quantidadeSolicitada;
    private SituacaoOferta situacao;
    private BigDecimal precoUnitario;
    private String observacao;

    /** Reconstrói um item de cotação existente. */
    public CotacaoItem(ItemId item, BigDecimal quantidadeSolicitada, SituacaoOferta situacao,
                       BigDecimal precoUnitario, String observacao) {
        this.item = Objects.requireNonNull(item, "item é obrigatório");
        this.quantidadeSolicitada = Validacoes.exigirPositivo(quantidadeSolicitada, "quantidadeSolicitada");
        this.situacao = Objects.requireNonNull(situacao, "situacao é obrigatória");
        if (situacao == SituacaoOferta.COTADA) {
            Validacoes.exigirPositivo(precoUnitario, "precoUnitario");
        } else if (precoUnitario != null) {
            throw new IllegalArgumentException("item " + situacao + " não tem preço");
        }
        this.precoUnitario = precoUnitario;
        this.observacao = Validacoes.textoOpcional(observacao);
    }

    static CotacaoItem novo(ItemId item, BigDecimal quantidadeSolicitada) {
        return new CotacaoItem(item, quantidadeSolicitada, SituacaoOferta.SEM_RESPOSTA, null, null);
    }

    void responder(RespostaItem resposta) {
        if (resposta.disponivel()) {
            situacao = SituacaoOferta.COTADA;
            precoUnitario = resposta.precoUnitario();
        } else {
            situacao = SituacaoOferta.INDISPONIVEL;
            precoUnitario = null;
        }
        observacao = resposta.observacao();
    }

    /** Como oferta para a comparação. Sem resposta, usa o último preço praticado, se houver. */
    OfertaItem comoOferta(FornecedorId fornecedor, Optional<BigDecimal> ultimoPrecoPraticado) {
        return switch (situacao) {
            case COTADA -> OfertaItem.cotada(item, fornecedor, precoUnitario, quantidadeSolicitada);
            case INDISPONIVEL -> OfertaItem.indisponivel(item, fornecedor, quantidadeSolicitada);
            case SEM_RESPOSTA -> OfertaItem.semResposta(item, fornecedor, ultimoPrecoPraticado.orElse(null),
                    quantidadeSolicitada);
        };
    }

    public ItemId item() {
        return item;
    }

    public BigDecimal quantidadeSolicitada() {
        return quantidadeSolicitada;
    }

    public SituacaoOferta situacao() {
        return situacao;
    }

    public BigDecimal precoUnitario() {
        return precoUnitario;
    }

    public String observacao() {
        return observacao;
    }
}
