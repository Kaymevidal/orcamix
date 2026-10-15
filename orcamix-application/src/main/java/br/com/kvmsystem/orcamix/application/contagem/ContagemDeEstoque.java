package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.necessidade.CalculoNecessidade;
import br.com.kvmsystem.orcamix.domain.necessidade.ResultadoNecessidade;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;

/** Passo 1 da semana: o responsável lança o que tem de cada item, direto ou pelas listas dos funcionários. */
public final class ContagemDeEstoque {

    private final ContagemRepository contagens;
    private final CotacaoRepository cotacoes;
    private final ItemRepository itens;
    private final EstabelecimentoRepository estabelecimentos;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final RegistroDeAtividades registro;

    public ContagemDeEstoque(ContagemRepository contagens, CotacaoRepository cotacoes, ItemRepository itens,
                             EstabelecimentoRepository estabelecimentos, TransactionRunner transacao, Clock relogio,
                             RegistroDeAtividades registro) {
        this.contagens = contagens;
        this.cotacoes = cotacoes;
        this.itens = itens;
        this.estabelecimentos = estabelecimentos;
        this.transacao = transacao;
        this.relogio = relogio;
        this.registro = registro;
    }

    /** Abre a contagem com a data de hoje no fuso do restaurante. */
    public ContagemId abrir(EstabelecimentoId estabelecimento, String responsavel) {
        return transacao.inTransaction(() -> {
            if (contagens.findAberta(estabelecimento).isPresent()) {
                throw new ErroDeAplicacao(Erro.CONTAGEM_JA_ABERTA, null);
            }
            Estabelecimento restaurante = estabelecimentos.findById(estabelecimento).orElseThrow(() ->
                    new ErroDeAplicacao(Erro.ESTABELECIMENTO_NAO_ENCONTRADO, "estabelecimento " + estabelecimento));
            Contagem contagem = Contagem.abrir(restaurante.hoje(relogio.instant()), responsavel);
            contagens.save(estabelecimento, contagem);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.CONTAGEM_ABERTA,
                    "Contagem de " + Detalhe.data(contagem.data()));
            return contagem.id();
        });
    }

    public Optional<Contagem> contagemAberta(EstabelecimentoId estabelecimento) {
        return contagens.findAberta(estabelecimento);
    }

    public void registrar(EstabelecimentoId estabelecimento, ContagemId contagemId, ItemId itemId,
                          BigDecimal quantidade) {
        if (quantidade == null || quantidade.signum() < 0) {
            throw new ErroDeAplicacao(Erro.QUANTIDADE_INVALIDA, "quantidade: " + quantidade);
        }
        transacao.runInTransaction(() -> {
            Contagem contagem = carregarAberta(estabelecimento, contagemId);
            Item item = itens.findById(estabelecimento, itemId)
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + itemId));
            if (!item.ativo()) {
                throw new ErroDeAplicacao(Erro.ITEM_INATIVO, item.descricao());
            }
            Optional<BigDecimal> antes = contagem.quantidadeContada(itemId);
            contagem.registrar(itemId, quantidade);
            contagens.save(estabelecimento, contagem);
            String unidade = " " + item.unidade().sigla();
            if (antes.isEmpty()) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.QUANTIDADE_REGISTRADA,
                        item.descricao() + ": " + Detalhe.quantidade(quantidade) + unidade);
            } else if (antes.get().compareTo(quantidade) != 0) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.QUANTIDADE_REGISTRADA, item.descricao() + ": "
                        + Detalhe.quantidade(antes.get()) + " → " + Detalhe.quantidade(quantidade) + unidade);
            }
        });
    }

    /** O item volta a ser "não contado" — e fica fora da cotação. */
    public void desfazer(EstabelecimentoId estabelecimento, ContagemId contagemId, ItemId itemId) {
        transacao.runInTransaction(() -> {
            Contagem contagem = carregarAberta(estabelecimento, contagemId);
            Optional<BigDecimal> antes = contagem.quantidadeContada(itemId);
            contagem.desfazer(itemId);
            contagens.save(estabelecimento, contagem);
            if (antes.isPresent()) {
                Optional<Item> item = itens.findById(estabelecimento, itemId);
                registro.peloUsuario(estabelecimento, TipoDeAtividade.QUANTIDADE_LIMPA,
                        item.map(Item::descricao).orElse("Item") + " (era " + Detalhe.quantidade(antes.get())
                                + item.map(i -> " " + i.unidade().sigla()).orElse("") + ")");
            }
        });
    }

    /**
     * Encerra a contagem. Lista que o funcionário nunca enviou não impede: os
     * itens dela ficam sem contagem e fora da cotação.
     */
    public void fechar(EstabelecimentoId estabelecimento, ContagemId contagemId) {
        transacao.runInTransaction(() -> {
            Contagem contagem = carregarAberta(estabelecimento, contagemId);
            long aguardando = contagem.listas().stream().filter(ListaDeContagem::aguardandoRevisao).count();
            if (aguardando > 0) {
                throw new ErroDeAplicacao(Erro.LISTA_AGUARDANDO_REVISAO, aguardando + " lista(s)");
            }
            contagem.fechar();
            contagens.save(estabelecimento, contagem);
            long ativos = itens.findByAtivoTrue(estabelecimento).size();
            registro.peloUsuario(estabelecimento, TipoDeAtividade.CONTAGEM_FECHADA,
                    "Contagem de " + Detalhe.data(contagem.data()) + ": " + contagem.estoqueContado().size()
                            + " de " + Detalhe.contagem(ativos, "item contado", "itens contados"));
        });
    }

    /**
     * Volta a contagem fechada para aberta, para corrigir um número antes de
     * cotar. Só a mais recente, e só se ela ainda não virou cotação — ou se a
     * cotação foi cancelada. Cotação em cima de contagem reaberta compraria com
     * números que já não são os da tela.
     */
    public void reabrir(EstabelecimentoId estabelecimento, ContagemId contagemId) {
        transacao.runInTransaction(() -> {
            Contagem contagem = carregar(estabelecimento, contagemId);
            if (contagem.aberta() || contagens.findAberta(estabelecimento).isPresent()) {
                throw new ErroDeAplicacao(Erro.CONTAGEM_JA_ABERTA, "contagem " + contagemId);
            }
            boolean maisRecente = contagens.findMaisRecente(estabelecimento)
                    .filter(recente -> recente.id().equals(contagemId)).isPresent();
            if (!maisRecente) {
                throw new ErroDeAplicacao(Erro.CONTAGEM_ANTIGA, "contagem " + contagemId);
            }
            Optional<Cotacao> cotacao = cotacoes.findMaisRecente(estabelecimento)
                    .filter(c -> c.contagem().equals(contagemId) && c.status() != StatusCotacao.CANCELADA);
            if (cotacao.isPresent()) {
                throw new ErroDeAplicacao(Erro.CONTAGEM_JA_COTADA, "cotação " + cotacao.get().id());
            }
            contagem.reabrir();
            contagens.save(estabelecimento, contagem);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.CONTAGEM_REABERTA,
                    "Contagem de " + Detalhe.data(contagem.data()));
        });
    }

    /**
     * Quanto comprar com o que foi contado até agora. Funciona com a contagem
     * aberta, para o usuário ver o resultado antes de fechar.
     */
    public ResultadoNecessidade necessidade(EstabelecimentoId estabelecimento, ContagemId contagemId) {
        Contagem contagem = carregar(estabelecimento, contagemId);
        return CalculoNecessidade.calcular(itens.findAll(estabelecimento), contagem.estoqueContado());
    }

    private Contagem carregarAberta(EstabelecimentoId estabelecimento, ContagemId id) {
        Contagem contagem = carregar(estabelecimento, id);
        if (!contagem.aberta()) {
            throw new ErroDeAplicacao(Erro.CONTAGEM_FECHADA, "contagem " + id);
        }
        return contagem;
    }

    private Contagem carregar(EstabelecimentoId estabelecimento, ContagemId id) {
        return contagens.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTAGEM_NAO_ENCONTRADA, "contagem " + id));
    }
}
