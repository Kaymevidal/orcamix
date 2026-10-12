package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.necessidade.CalculoNecessidade;
import br.com.kvmsystem.orcamix.domain.necessidade.ResultadoNecessidade;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

/** Passo 1 da semana: o usuário percorre a câmara fria e lança o que tem de cada item. */
public final class ContagemDeEstoque {

    private final ContagemRepository contagens;
    private final ItemRepository itens;
    private final TransactionRunner transacao;
    private final Clock relogio;

    public ContagemDeEstoque(ContagemRepository contagens, ItemRepository itens,
                             TransactionRunner transacao, Clock relogio) {
        this.contagens = contagens;
        this.itens = itens;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public ContagemId abrir(String responsavel) {
        return transacao.inTransaction(() -> {
            if (contagens.findAberta().isPresent()) {
                throw new ErroDeAplicacao(Erro.CONTAGEM_JA_ABERTA, null);
            }
            Contagem contagem = Contagem.abrir(LocalDate.now(relogio), responsavel);
            contagens.save(contagem);
            return contagem.id();
        });
    }

    public Optional<Contagem> contagemAberta() {
        return contagens.findAberta();
    }

    public void registrar(ContagemId contagemId, ItemId itemId, BigDecimal quantidade) {
        if (quantidade == null || quantidade.signum() < 0) {
            throw new ErroDeAplicacao(Erro.QUANTIDADE_INVALIDA, "quantidade: " + quantidade);
        }
        transacao.runInTransaction(() -> {
            Contagem contagem = carregarAberta(contagemId);
            Item item = itens.findById(itemId)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + itemId));
            if (!item.ativo()) {
                throw new ErroDeAplicacao(Erro.ITEM_INATIVO, item.descricao());
            }
            contagem.registrar(itemId, quantidade);
            contagens.save(contagem);
        });
    }

    /** O item volta a ser "não contado" — e fica fora da cotação. */
    public void desfazer(ContagemId contagemId, ItemId itemId) {
        transacao.runInTransaction(() -> {
            Contagem contagem = carregarAberta(contagemId);
            contagem.desfazer(itemId);
            contagens.save(contagem);
        });
    }

    /**
     * Encerra a contagem. Lista que o funcionário nunca enviou não impede: os
     * itens dela ficam sem contagem e fora da cotação.
     */
    public void fechar(ContagemId contagemId) {
        transacao.runInTransaction(() -> {
            Contagem contagem = carregarAberta(contagemId);
            long aguardando = contagem.listas().stream().filter(ListaDeContagem::aguardandoRevisao).count();
            if (aguardando > 0) {
                throw new ErroDeAplicacao(Erro.LISTA_AGUARDANDO_REVISAO, aguardando + " lista(s)");
            }
            contagem.fechar();
            contagens.save(contagem);
        });
    }

    /**
     * Quanto comprar com o que foi contado até agora. Funciona com a contagem
     * aberta, para o usuário ver o resultado antes de fechar.
     */
    public ResultadoNecessidade necessidade(ContagemId contagemId) {
        Contagem contagem = carregar(contagemId);
        return CalculoNecessidade.calcular(itens.findAll(), contagem.estoqueContado());
    }

    private Contagem carregarAberta(ContagemId id) {
        Contagem contagem = carregar(id);
        if (!contagem.aberta()) {
            throw new ErroDeAplicacao(Erro.CONTAGEM_FECHADA, "contagem " + id);
        }
        return contagem;
    }

    private Contagem carregar(ContagemId id) {
        return contagens.findById(id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTAGEM_NAO_ENCONTRADA, "contagem " + id));
    }
}
