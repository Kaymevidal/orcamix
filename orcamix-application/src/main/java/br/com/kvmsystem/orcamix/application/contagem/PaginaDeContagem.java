package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.application.contagem.ListaParaContar.ItemParaContar;
import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.NoEstabelecimento;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A página que o funcionário abre pelo link do WhatsApp, sem login: vê os
 * itens da lista dele, conta e envia — uma vez só. O restaurante vem do token.
 */
public final class PaginaDeContagem {

    private final ContagemRepository contagens;
    private final ItemRepository itens;
    private final FuncionarioRepository funcionarios;
    private final EstabelecimentoRepository estabelecimentos;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final RegistroDeAtividades registro;

    public PaginaDeContagem(ContagemRepository contagens, ItemRepository itens, FuncionarioRepository funcionarios,
                            EstabelecimentoRepository estabelecimentos, TransactionRunner transacao, Clock relogio,
                            RegistroDeAtividades registro) {
        this.contagens = contagens;
        this.itens = itens;
        this.funcionarios = funcionarios;
        this.estabelecimentos = estabelecimentos;
        this.transacao = transacao;
        this.relogio = relogio;
        this.registro = registro;
    }

    /**
     * A lista para contar. Depois do envio, ou com a contagem fechada, a página
     * volta sem itens: o funcionário não vê mais a lista nem o que digitou.
     */
    public ListaParaContar abrir(String token) {
        NoEstabelecimento<Contagem> encontrada = carregar(token);
        EstabelecimentoId estabelecimento = encontrada.estabelecimento();
        Contagem contagem = encontrada.valor();
        ListaDeContagem lista = contagem.listaPorToken(token).orElseThrow();
        Funcionario funcionario = funcionarios.findById(estabelecimento, lista.funcionario()).orElseThrow();
        String nomeDoRestaurante = estabelecimentos.findById(estabelecimento).orElseThrow().nome();
        if (!contagem.aberta() || !lista.aceitaEnvio()) {
            return new ListaParaContar(nomeDoRestaurante, funcionario.nome(), false, List.of());
        }

        Map<ItemId, Item> itensPorId = itens.findAll(estabelecimento).stream()
                .collect(Collectors.toMap(Item::id, Function.identity()));
        List<ItemParaContar> itensParaContar = lista.itens().stream()
                .map(itensPorId::get)
                .sorted(Comparator.comparing(Item::localEstoque, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(Item::descricao, String.CASE_INSENSITIVE_ORDER))
                .map(item -> new ItemParaContar(item.id(), item.descricao(), item.unidade(), item.localEstoque()))
                .toList();
        return new ListaParaContar(nomeDoRestaurante, funcionario.nome(), true, itensParaContar);
    }

    /**
     * Grava o que o funcionário contou e fecha o link: é um envio só. Item com
     * quantidade nula ficou em branco — não foi contado.
     */
    public void enviar(String token, Map<ItemId, BigDecimal> quantidades) {
        Map<ItemId, BigDecimal> preenchidas = new LinkedHashMap<>();
        quantidades.forEach((item, quantidade) -> {
            if (quantidade != null) {
                if (quantidade.signum() < 0) {
                    throw new ErroDeAplicacao(Erro.QUANTIDADE_INVALIDA, "quantidade: " + quantidade);
                }
                preenchidas.put(item, quantidade);
            }
        });
        transacao.runInTransaction(() -> {
            NoEstabelecimento<Contagem> encontrada = carregar(token);
            Contagem contagem = encontrada.valor();
            ListaDeContagem lista = contagem.listaPorToken(token).orElseThrow();
            if (!contagem.aberta() || !lista.aceitaEnvio()) {
                throw new ErroDeAplicacao(Erro.LINK_ENCERRADO, "lista " + lista.id() + " (" + lista.status() + ")");
            }
            ErroDeAplicacao.validando(() -> contagem.receberLista(token, preenchidas, relogio.instant()));
            contagens.save(encontrada.estabelecimento(), contagem);
            Funcionario funcionario = funcionarios.findById(encontrada.estabelecimento(), lista.funcionario())
                    .orElseThrow();
            registro.por(encontrada.estabelecimento(), Autor.funcionario(funcionario.id(), funcionario.nome()),
                    TipoDeAtividade.LISTA_RECEBIDA, preenchidas.size() + " de "
                            + Detalhe.contagem(lista.itens().size(), "item contado", "itens contados"));
        });
    }

    private NoEstabelecimento<Contagem> carregar(String token) {
        if (token == null || token.isBlank()) {
            throw new ErroDeAplicacao(Erro.LINK_INVALIDO, "token vazio");
        }
        return contagens.findByTokenDeLista(token)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.LINK_INVALIDO, "token desconhecido"));
    }
}
