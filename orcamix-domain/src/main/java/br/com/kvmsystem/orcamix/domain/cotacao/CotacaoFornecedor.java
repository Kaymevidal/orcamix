package br.com.kvmsystem.orcamix.domain.cotacao;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A parte da rodada que vai para um fornecedor: só os itens que ele vende,
 * com a quantidade já na embalagem dele. O token é o que vira o link público.
 */
public final class CotacaoFornecedor {

    private final FornecedorId fornecedor;
    private String token;
    private Instant respondidaEm;
    private final Map<ItemId, CotacaoItem> itens;

    /** Reconstrói a parte de um fornecedor numa cotação existente. */
    public CotacaoFornecedor(FornecedorId fornecedor, String token, Instant respondidaEm, List<CotacaoItem> itens) {
        this.fornecedor = Objects.requireNonNull(fornecedor, "fornecedor é obrigatório");
        this.token = Validacoes.textoOpcional(token);
        this.respondidaEm = respondidaEm;
        Objects.requireNonNull(itens, "itens é obrigatório");
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("fornecedor " + fornecedor + " sem itens na cotação");
        }
        this.itens = new LinkedHashMap<>();
        for (CotacaoItem item : itens) {
            if (this.itens.put(item.item(), item) != null) {
                throw new IllegalArgumentException("item " + item.item() + " repetido para o fornecedor " + fornecedor);
            }
        }
    }

    static CotacaoFornecedor novo(FornecedorId fornecedor, List<CotacaoItem> itens) {
        return new CotacaoFornecedor(fornecedor, null, null, itens);
    }

    void definirToken(String token) {
        this.token = Validacoes.exigirTexto(token, "token");
    }

    void registrarResposta(List<RespostaItem> respostas, Instant respondidaEm) {
        Objects.requireNonNull(respondidaEm, "respondidaEm é obrigatório");
        for (RespostaItem resposta : respostas) {
            CotacaoItem item = itens.get(resposta.item());
            if (item == null) {
                throw new IllegalArgumentException(
                        "resposta para o item " + resposta.item() + ", que não foi pedido ao fornecedor " + fornecedor);
            }
            item.responder(resposta);
        }
        this.respondidaEm = respondidaEm;
    }

    public boolean respondeu() {
        return respondidaEm != null;
    }

    public FornecedorId fornecedor() {
        return fornecedor;
    }

    public Optional<String> token() {
        return Optional.ofNullable(token);
    }

    public Optional<Instant> respondidaEm() {
        return Optional.ofNullable(respondidaEm);
    }

    public List<CotacaoItem> itens() {
        return List.copyOf(itens.values());
    }

    Optional<CotacaoItem> item(ItemId item) {
        return Optional.ofNullable(itens.get(item));
    }
}
