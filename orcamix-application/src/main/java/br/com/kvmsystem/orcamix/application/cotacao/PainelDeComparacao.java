package br.com.kvmsystem.orcamix.application.cotacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.comparacao.ComparacaoPrecos;
import br.com.kvmsystem.orcamix.domain.comparacao.ResultadoComparacao;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Passos 6 e 7 da semana: compara os preços, aponta o melhor de cada item e
 * deixa o usuário trocar qualquer escolha com um clique. As trocas ficam
 * gravadas na cotação.
 */
public final class PainelDeComparacao {

    private final CotacaoRepository cotacoes;
    private final ItemRepository itens;
    private final FornecedorRepository fornecedores;
    private final HistoricoPrecoRepository historico;
    private final TransactionRunner transacao;

    public PainelDeComparacao(CotacaoRepository cotacoes, ItemRepository itens, FornecedorRepository fornecedores,
                              HistoricoPrecoRepository historico, TransactionRunner transacao) {
        this.cotacoes = cotacoes;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.historico = historico;
        this.transacao = transacao;
    }

    public Painel montar(CotacaoId id) {
        return montar(carregar(id));
    }

    public Painel trocarFornecedor(CotacaoId id, ItemId item, FornecedorId fornecedor) {
        return transacao.inTransaction(() -> {
            Cotacao cotacao = carregarEmAndamento(id);
            if (!montar(cotacao).comparacao().podeSobrescrever(item, fornecedor)) {
                throw new ErroDeAplicacao(Erro.TROCA_INVALIDA, "item " + item + ", fornecedor " + fornecedor);
            }
            cotacao.escolherFornecedor(item, fornecedor);
            cotacoes.save(cotacao);
            return montar(cotacao);
        });
    }

    /** Volta o item para a sugestão do sistema. */
    public Painel desfazerTroca(CotacaoId id, ItemId item) {
        return transacao.inTransaction(() -> {
            Cotacao cotacao = carregarEmAndamento(id);
            cotacao.desfazerEscolha(item);
            cotacoes.save(cotacao);
            return montar(cotacao);
        });
    }

    private Painel montar(Cotacao cotacao) {
        ResultadoComparacao comparacao = ComparacaoPrecos.comparar(cotacao.ofertas(historico::findUltimoPreco));
        List<ItemId> descartadas = new ArrayList<>();
        for (var troca : cotacao.escolhasManuais().entrySet()) {
            if (comparacao.podeSobrescrever(troca.getKey(), troca.getValue())) {
                comparacao = comparacao.sobrescrever(troca.getKey(), troca.getValue());
            } else {
                descartadas.add(troca.getKey());
            }
        }

        Set<ItemId> itensDaCotacao = new HashSet<>(cotacao.itens());
        Map<ItemId, Item> itensPorId = itens.findAll().stream()
                .filter(item -> itensDaCotacao.contains(item.id()))
                .collect(Collectors.toMap(Item::id, Function.identity()));
        Set<FornecedorId> fornecedoresDaCotacao = cotacao.fornecedores().stream()
                .map(parte -> parte.fornecedor())
                .collect(Collectors.toSet());
        Map<FornecedorId, Fornecedor> fornecedoresPorId = fornecedores.findAll().stream()
                .filter(fornecedor -> fornecedoresDaCotacao.contains(fornecedor.id()))
                .collect(Collectors.toMap(Fornecedor::id, Function.identity()));

        return new Painel(cotacao.id(), cotacao.status(), cotacao.quantidadeQueResponderam(),
                cotacao.fornecedores().size(), comparacao, itensPorId, fornecedoresPorId, descartadas);
    }

    private Cotacao carregarEmAndamento(CotacaoId id) {
        Cotacao cotacao = carregar(id);
        if (cotacao.status() == StatusCotacao.FECHADA) {
            throw new ErroDeAplicacao(Erro.COTACAO_FECHADA, "cotação " + id);
        }
        return cotacao;
    }

    private Cotacao carregar(CotacaoId id) {
        return cotacoes.findById(id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.COTACAO_NAO_ENCONTRADA, "cotação " + id));
    }
}
