package br.com.kvmsystem.orcamix.application.plataforma;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.CatalogoRepository;
import br.com.kvmsystem.orcamix.application.port.ContaDeFornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.SessaoDoFornecedor;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.plataforma.AreaDeEntrega;
import br.com.kvmsystem.orcamix.domain.plataforma.Catalogo;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedor;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;
import br.com.kvmsystem.orcamix.domain.plataforma.ItemDeCatalogo;
import br.com.kvmsystem.orcamix.domain.plataforma.Promocao;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * O que o fornecedor com conta na plataforma faz: publica preço, cria
 * promoção, marca o que acabou e diz onde entrega.
 *
 * <p>Todo método trabalha sobre o fornecedor <em>logado</em>, lido da
 * {@link SessaoDoFornecedor} — nunca sobre um id que venha do formulário. É o
 * mesmo cuidado que o {@code estabelecimento_id} tem do lado do restaurante: o
 * fornecedor não alcança o catálogo de outro nem errando a URL.
 *
 * <p>Esta classe não enxerga nada do restaurante. Estoque, consumo, cotação,
 * comparação de preço e total de compra não entram aqui, por desenho.
 */
public final class PortalDoFornecedor {

    private final ContaDeFornecedorRepository contas;
    private final CatalogoRepository catalogos;
    private final SessaoDoFornecedor sessao;
    private final TransactionRunner transacao;
    private final Clock relogio;

    public PortalDoFornecedor(ContaDeFornecedorRepository contas, CatalogoRepository catalogos,
                              SessaoDoFornecedor sessao, TransactionRunner transacao, Clock relogio) {
        this.contas = contas;
        this.catalogos = catalogos;
        this.sessao = sessao;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /**
     * Publica ou atualiza o preço de um produto. Produto que já existe mantém a
     * marca cadastrada e recebe a data de hoje — é a data que o restaurante vê.
     */
    public void publicarPreco(String produto, Unidade unidade, BigDecimal preco) {
        exigirPrecoPositivo(preco);
        transacao.runInTransaction(() -> {
            ContaDeFornecedorId eu = fornecedorAtivo().id();
            Catalogo catalogo = catalogos.doFornecedor(eu);
            aplicarPreco(catalogo, produto, unidade, preco);
            catalogos.save(catalogo);
        });
    }

    /**
     * Publica a lista inteira de uma vez — é o caminho da planilha. Tudo ou
     * nada: uma linha com preço zerado derruba o envio todo, em vez de deixar
     * o catálogo meio atualizado e o fornecedor sem saber onde parou.
     */
    public void publicarLista(List<PrecoAPublicar> precos) {
        Objects.requireNonNull(precos, "precos é obrigatório");
        precos.forEach(linha -> exigirPrecoPositivo(linha.preco()));
        transacao.runInTransaction(() -> {
            ContaDeFornecedorId eu = fornecedorAtivo().id();
            Catalogo catalogo = catalogos.doFornecedor(eu);
            for (PrecoAPublicar linha : precos) {
                aplicarPreco(catalogo, linha.produto(), linha.unidade(), linha.preco());
            }
            catalogos.save(catalogo);
        });
    }

    /** Acabou o produto. Ele sai da vitrine sem perder o preço nem o histórico. */
    public void marcarIndisponivel(String produto) {
        transacao.runInTransaction(() -> {
            Catalogo catalogo = catalogos.doFornecedor(fornecedorAtivo().id());
            ItemDeCatalogo item = exigirItem(catalogo, produto);
            item.marcarIndisponivel();
            catalogos.save(catalogo);
        });
    }

    /** Voltou a ter. A data de publicação é carimbada de novo. */
    public void marcarDisponivel(String produto) {
        transacao.runInTransaction(() -> {
            Catalogo catalogo = catalogos.doFornecedor(fornecedorAtivo().id());
            ItemDeCatalogo item = exigirItem(catalogo, produto);
            item.marcarDisponivel(relogio.instant());
            catalogos.save(catalogo);
        });
    }

    /**
     * Cria uma promoção para um produto que já está no catálogo. A promoção não
     * apaga o preço de tabela: ela vale no período e volta sozinha ao fim dele.
     *
     * @param quantidadeMinima opcional — abaixo dela vale o preço de tabela
     */
    public void criarPromocao(String produto, BigDecimal preco, LocalDate inicio, LocalDate fim,
                              BigDecimal quantidadeMinima, String observacao) {
        exigirPrecoPositivo(preco);
        Objects.requireNonNull(inicio, "início é obrigatório");
        Objects.requireNonNull(fim, "fim é obrigatório");
        if (fim.isBefore(inicio)) {
            throw new ErroDeAplicacao(Erro.PERIODO_DA_PROMOCAO_INVALIDO, inicio + " a " + fim);
        }
        transacao.runInTransaction(() -> {
            Catalogo catalogo = catalogos.doFornecedor(fornecedorAtivo().id());
            exigirItem(catalogo, produto);
            Promocao promocao = ErroDeAplicacao.validando(() ->
                    new Promocao(produto, preco, inicio, fim, quantidadeMinima, observacao, false));
            catalogo.adicionar(promocao);
            catalogos.save(catalogo);
        });
    }

    /** Encerra a promoção antes do fim do período. */
    public void encerrarPromocao(String produto, LocalDate inicio) {
        Objects.requireNonNull(inicio, "início é obrigatório");
        transacao.runInTransaction(() -> {
            Catalogo catalogo = catalogos.doFornecedor(fornecedorAtivo().id());
            Promocao promocao = catalogo.promocoes().stream()
                    .filter(p -> !p.encerrada())
                    .filter(p -> p.inicio().equals(inicio))
                    .filter(p -> p.produto().equalsIgnoreCase(produto.trim()))
                    .findFirst()
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.PROMOCAO_NAO_ENCONTRADA, produto));
            promocao.encerrar();
            catalogos.save(catalogo);
        });
    }

    /**
     * Onde o caminhão vai. A cidade-base é sempre atendida; as outras entram na
     * mão, porque é o fornecedor que sabe onde entrega — o raio em quilômetros
     * fica guardado só como a intenção que ele declarou.
     */
    public void declararAreaDeEntrega(Cidade cidadeBase, int raioEmQuilometros, Set<Cidade> outrasCidades) {
        if (cidadeBase == null) {
            throw new ErroDeAplicacao(Erro.AREA_DE_ENTREGA_VAZIA, null);
        }
        transacao.runInTransaction(() -> {
            ContaDeFornecedor eu = fornecedorAtivo();
            AreaDeEntrega area = ErroDeAplicacao.validando(() ->
                    new AreaDeEntrega(cidadeBase, raioEmQuilometros,
                            outrasCidades == null ? Set.of() : outrasCidades));
            eu.alterarArea(area);
            contas.save(eu);
        });
    }

    /** O catálogo do fornecedor logado, para a tela dele. */
    public Catalogo meuCatalogo() {
        return catalogos.doFornecedor(fornecedorAtivo().id());
    }

    /** A conta do fornecedor logado, para a tela dele. */
    public ContaDeFornecedor minhaConta() {
        return fornecedorAtivo();
    }

    private void aplicarPreco(Catalogo catalogo, String produto, Unidade unidade, BigDecimal preco) {
        Objects.requireNonNull(unidade, "unidade é obrigatória");
        Optional<ItemDeCatalogo> existente = catalogo.item(produto);
        if (existente.isPresent() && existente.get().unidade() == unidade) {
            existente.get().republicar(preco, relogio.instant());
            return;
        }
        ItemDeCatalogo item = ErroDeAplicacao.validando(() ->
                ItemDeCatalogo.publicado(produto, unidade, preco, relogio.instant()));
        catalogo.publicar(item);
    }

    private static ItemDeCatalogo exigirItem(Catalogo catalogo, String produto) {
        return catalogo.item(produto)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.PRODUTO_FORA_DO_CATALOGO, produto));
    }

    private static void exigirPrecoPositivo(BigDecimal preco) {
        if (preco == null || preco.signum() <= 0) {
            throw new ErroDeAplicacao(Erro.PRECO_PUBLICADO_INVALIDO, String.valueOf(preco));
        }
    }

    private ContaDeFornecedor fornecedorAtivo() {
        ContaDeFornecedor conta = contas.findById(sessao.fornecedorLogado())
                .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTA_DE_FORNECEDOR_NAO_ENCONTRADA, null));
        if (!conta.ativo()) {
            throw new ErroDeAplicacao(Erro.CONTA_DE_FORNECEDOR_INATIVA, null);
        }
        return conta;
    }

    /** Uma linha da planilha de preços do fornecedor. */
    public record PrecoAPublicar(String produto, Unidade unidade, BigDecimal preco) {
    }
}
