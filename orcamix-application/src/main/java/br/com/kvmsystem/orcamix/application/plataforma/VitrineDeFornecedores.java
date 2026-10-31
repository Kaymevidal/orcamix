package br.com.kvmsystem.orcamix.application.plataforma;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.CatalogoRepository;
import br.com.kvmsystem.orcamix.application.port.ContaDeFornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.plataforma.Catalogo;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedor;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;
import br.com.kvmsystem.orcamix.domain.plataforma.PrecoVigente;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * O que o restaurante vê: os fornecedores da plataforma que entregam na cidade
 * dele, com o preço publicado por cada um.
 *
 * <p>Isto é consulta, não decisão. A vitrine ordena pelo preço por unidade para
 * a tela ficar legível, mas não escolhe fornecedor: prazo de entrega, pedido
 * mínimo e relacionamento não estão na tabela de preço, e é o usuário que
 * decide — a mesma regra do painel de comparação.
 *
 * <p>Fornecedor sem conta na plataforma não aparece aqui, e isso é esperado:
 * ele continua sendo cotado pelo link do WhatsApp, pela agenda do restaurante.
 * A vitrine soma ao fluxo por link, não o substitui.
 */
public final class VitrineDeFornecedores {

    private final ContaDeFornecedorRepository contas;
    private final CatalogoRepository catalogos;
    private final EstabelecimentoRepository estabelecimentos;
    private final Clock relogio;

    public VitrineDeFornecedores(ContaDeFornecedorRepository contas, CatalogoRepository catalogos,
                                 EstabelecimentoRepository estabelecimentos, Clock relogio) {
        this.contas = contas;
        this.catalogos = catalogos;
        this.estabelecimentos = estabelecimentos;
        this.relogio = relogio;
    }

    /**
     * Os fornecedores que entregam na cidade do restaurante, do que tem mais
     * produto publicado para o que tem menos.
     *
     * @throws ErroDeAplicacao se o restaurante ainda não informou a cidade
     */
    public List<FornecedorNaVitrine> listar(EstabelecimentoId estabelecimento) {
        Estabelecimento restaurante = restaurante(estabelecimento);
        Cidade cidade = cidadeDe(restaurante);
        LocalDate hoje = restaurante.hoje(relogio.instant());
        List<ContaDeFornecedor> ativos = contas.findAtivosQueAtendem(cidade);
        List<Catalogo> deTodos = catalogos.deTodos(ativos.stream().map(ContaDeFornecedor::id).toList());
        Map<ContaDeFornecedorId, Catalogo> porFornecedor = indexar(deTodos);

        List<FornecedorNaVitrine> vitrine = new ArrayList<>();
        for (ContaDeFornecedor conta : ativos) {
            Catalogo catalogo = porFornecedor.getOrDefault(conta.id(), Catalogo.vazio(conta.id()));
            vitrine.add(new FornecedorNaVitrine(conta.id(), conta.nomeVisivel(), conta.area().cidadeBase(),
                    catalogo.disponiveis().size(), catalogo.promocoesVigentesEm(hoje).size()));
        }
        vitrine.sort(Comparator.comparingInt(FornecedorNaVitrine::produtosPublicados).reversed()
                .thenComparing(FornecedorNaVitrine::nome, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(vitrine);
    }

    /**
     * Quem tem este produto e a que preço, do mais barato por unidade para o
     * mais caro. Fornecedor que marcou o produto como indisponível fica fora.
     *
     * @param quantidade a quantidade que o restaurante pretende comprar — é ela
     *                   que diz se a promoção com mínimo vale ou não
     */
    public List<OfertaNaVitrine> ofertasDe(EstabelecimentoId estabelecimento, String produto,
                                           BigDecimal quantidade) {
        Objects.requireNonNull(produto, "produto é obrigatório");
        Estabelecimento restaurante = restaurante(estabelecimento);
        Cidade cidade = cidadeDe(restaurante);
        LocalDate hoje = restaurante.hoje(relogio.instant());
        List<ContaDeFornecedor> ativos = contas.findAtivosQueAtendem(cidade);
        Map<ContaDeFornecedorId, Catalogo> porFornecedor =
                indexar(catalogos.deTodos(ativos.stream().map(ContaDeFornecedor::id).toList()));

        List<OfertaNaVitrine> ofertas = new ArrayList<>();
        for (ContaDeFornecedor conta : ativos) {
            Catalogo catalogo = porFornecedor.get(conta.id());
            if (catalogo == null) {
                continue;
            }
            Optional<PrecoVigente> preco = catalogo.precoVigente(produto, quantidade, hoje);
            preco.ifPresent(p -> ofertas.add(new OfertaNaVitrine(conta.id(), conta.nomeVisivel(), p)));
        }
        ofertas.sort(Comparator.comparing((OfertaNaVitrine o) -> o.preco().preco())
                .thenComparing(OfertaNaVitrine::nomeDoFornecedor, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(ofertas);
    }

    /** O catálogo de um fornecedor, para a tela que o restaurante abre nele. */
    public Catalogo catalogoDe(EstabelecimentoId estabelecimento, ContaDeFornecedorId fornecedor) {
        Cidade cidade = cidadeDe(restaurante(estabelecimento));
        ContaDeFornecedor conta = contas.findById(fornecedor)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTA_DE_FORNECEDOR_NAO_ENCONTRADA, null));
        if (!conta.ativo() || !conta.atende(cidade)) {
            throw new ErroDeAplicacao(Erro.CONTA_DE_FORNECEDOR_NAO_ENCONTRADA, "não atende " + cidade);
        }
        return catalogos.doFornecedor(fornecedor);
    }

    private static Map<ContaDeFornecedorId, Catalogo> indexar(List<Catalogo> catalogos) {
        Map<ContaDeFornecedorId, Catalogo> porFornecedor = new HashMap<>();
        catalogos.forEach(catalogo -> porFornecedor.put(catalogo.fornecedor(), catalogo));
        return porFornecedor;
    }

    private static Cidade cidadeDe(Estabelecimento restaurante) {
        return restaurante.cidade()
                .orElseThrow(() -> new ErroDeAplicacao(Erro.CIDADE_DO_RESTAURANTE_NAO_INFORMADA, null));
    }

    private Estabelecimento restaurante(EstabelecimentoId estabelecimento) {
        return estabelecimentos.findById(estabelecimento)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.ESTABELECIMENTO_NAO_ENCONTRADO, null));
    }
}
