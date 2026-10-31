package br.com.kvmsystem.orcamix.application.plataforma;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.plataforma.AreaDeEntrega;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedor;
import br.com.kvmsystem.orcamix.domain.plataforma.PrecoVigente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os dois lados da plataforma: o fornecedor publicando e o restaurante vendo.
 *
 * <p>O que estes testes protegem, antes de qualquer tela existir: um fornecedor
 * não alcança o catálogo de outro, o restaurante só vê quem entrega na cidade
 * dele, e nada do restaurante aparece do lado do fornecedor.
 */
class VitrineEPortalTest {

    private static final Cidade ITAPETININGA = Cidade.de("Itapetininga", "SP");
    private static final Cidade SOROCABA = Cidade.de("Sorocaba", "SP");
    private static final Cidade MANAUS = Cidade.de("Manaus", "AM");

    private final Cenario c = new Cenario();
    private final PlataformaEmMemoria plataforma = new PlataformaEmMemoria();

    private final PortalDoFornecedor portal = new PortalDoFornecedor(plataforma.contas, plataforma.catalogos,
            plataforma.sessao, c.banco.transacao, c.relogio);
    private final VitrineDeFornecedores vitrine = new VitrineDeFornecedores(plataforma.contas, plataforma.catalogos,
            c.banco.estabelecimentos, c.relogio);

    private ContaDeFornecedor hortifruti;
    private ContaDeFornecedor carnes;
    private ContaDeFornecedor deManaus;

    @BeforeEach
    void montarPlataforma() {
        Estabelecimento restaurante = c.banco.estabelecimentos.findById(c.restaurante).orElseThrow();
        restaurante.alterarCidade(ITAPETININGA);
        c.banco.estabelecimentos.save(restaurante);

        hortifruti = ContaDeFornecedor.nova("11222333000181", "Hortifruti Boa Terra ME",
                "boaterra@exemplo.com", "+5515999990001", ITAPETININGA);
        hortifruti.alterarArea(new AreaDeEntrega(ITAPETININGA, 60, Set.of(SOROCABA)));
        carnes = ContaDeFornecedor.nova("44555666000172", "Carnes do Vale LTDA",
                "vale@exemplo.com", "+5515999990002", ITAPETININGA);
        deManaus = ContaDeFornecedor.nova("77888999000163", "Norte Alimentos LTDA",
                "norte@exemplo.com", "+5592999990003", MANAUS);
        plataforma.contas.save(hortifruti);
        plataforma.contas.save(carnes);
        plataforma.contas.save(deManaus);
    }

    private LocalDate hoje() {
        return c.banco.estabelecimentos.findById(c.restaurante).orElseThrow().hoje(c.relogio.instant());
    }

    // ---------- o fornecedor só mexe no próprio catálogo ----------

    @Test
    void publicarPrecoNaoEncostaNoCatalogoDeOutroFornecedor() {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));

        plataforma.sessao.logar(carnes.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("7.50"));

        assertThat(plataforma.catalogos.doFornecedor(hortifruti.id()).itens()).hasSize(1);
        assertThat(plataforma.catalogos.doFornecedor(hortifruti.id()).item("Tomate").orElseThrow().preco())
                .isEqualByComparingTo("6.90");
        assertThat(plataforma.catalogos.doFornecedor(carnes.id()).item("Tomate").orElseThrow().preco())
                .isEqualByComparingTo("7.50");
    }

    @Test
    void republicarTrocaOPrecoEDeixaDisponivelDeNovo() {
        plataforma.sessao.logar(carnes.id());
        portal.publicarPreco("Picanha", Unidade.KG, new BigDecimal("59.90"));
        portal.marcarIndisponivel("Picanha");
        portal.publicarPreco("Picanha", Unidade.KG, new BigDecimal("64.50"));

        var item = plataforma.catalogos.doFornecedor(carnes.id()).item("Picanha").orElseThrow();
        assertThat(item.preco()).isEqualByComparingTo("64.50");
        assertThat(item.disponivel()).isTrue();
    }

    @Test
    void contaDesativadaNaoPublica() {
        hortifruti.desativar();
        plataforma.contas.save(hortifruti);
        plataforma.sessao.logar(hortifruti.id());

        falhaCom(Erro.CONTA_DE_FORNECEDOR_INATIVA,
                () -> portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90")));
    }

    // ---------- a planilha é tudo ou nada ----------

    @Test
    void planilhaComLinhaZeradaNaoDeixaMeiaAtualizacao() {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));

        falhaCom(Erro.PRECO_PUBLICADO_INVALIDO, () -> portal.publicarLista(List.of(
                new PortalDoFornecedor.PrecoAPublicar("Cebola", Unidade.KG, new BigDecimal("4.20")),
                new PortalDoFornecedor.PrecoAPublicar("Alho", Unidade.KG, BigDecimal.ZERO))));

        assertThat(plataforma.catalogos.doFornecedor(hortifruti.id()).itens()).hasSize(1);
    }

    @Test
    void promocaoExigeOProdutoPublicado() {
        plataforma.sessao.logar(hortifruti.id());

        falhaCom(Erro.PRODUTO_FORA_DO_CATALOGO, () -> portal.criarPromocao("Maçã",
                new BigDecimal("3.00"), hoje(), hoje().plusDays(3), null, null));
    }

    @Test
    void promocaoComPeriodoInvertidoERecusada() {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));

        falhaCom(Erro.PERIODO_DA_PROMOCAO_INVALIDO, () -> portal.criarPromocao("Tomate",
                new BigDecimal("5.50"), hoje(), hoje().minusDays(1), null, null));
    }

    // ---------- a vitrine do restaurante ----------

    @Test
    void vitrineMostraSoQuemEntregaNaCidadeDoRestaurante() {
        List<FornecedorNaVitrine> listados = vitrine.listar(c.restaurante);

        assertThat(listados).hasSize(2);
        assertThat(listados).noneMatch(fornecedor -> fornecedor.nome().contains("Norte"));
    }

    @Test
    void fornecedorDesativadoSaiDaVitrine() {
        carnes.desativar();
        plataforma.contas.save(carnes);

        assertThat(vitrine.listar(c.restaurante)).hasSize(1);
    }

    @Test
    void restauranteSemCidadeNaoAbreAVitrine() {
        Estabelecimento semCidade = Estabelecimento.novo("Sem Cidade", c.relogio.getZone());
        c.banco.estabelecimentos.save(semCidade);

        falhaCom(Erro.CIDADE_DO_RESTAURANTE_NAO_INFORMADA, () -> vitrine.listar(semCidade.id()));
    }

    @Test
    void ofertasVemDoMaisBaratoParaOMaisCaro() {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));
        plataforma.sessao.logar(carnes.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("7.50"));

        List<OfertaNaVitrine> ofertas = vitrine.ofertasDe(c.restaurante, "Tomate", new BigDecimal("5"));

        assertThat(ofertas).hasSize(2);
        assertThat(ofertas.get(0).nomeDoFornecedor()).contains("Boa Terra");
        assertThat(ofertas.get(1).nomeDoFornecedor()).contains("Vale");
    }

    @Test
    void produtoIndisponivelSaiDaOfertaSemPerderOPreco() {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));
        portal.marcarIndisponivel("Tomate");

        assertThat(vitrine.ofertasDe(c.restaurante, "Tomate", new BigDecimal("5"))).isEmpty();
        assertThat(plataforma.catalogos.doFornecedor(hortifruti.id()).item("Tomate").orElseThrow().preco())
                .isEqualByComparingTo("6.90");
    }

    /**
     * A promoção com quantidade mínima é a borda que o restaurante enxerga na
     * tela: pedir pouco paga tabela, pedir a caixa fechada paga promoção.
     */
    @ParameterizedTest(name = "comprando {0} -> R$ {1}, promocional={2}")
    @CsvSource({
            "1,   6.90, false",
            "19,  6.90, false",
            "20,  5.50, true",
            "100, 5.50, true",
    })
    void promocaoComMinimoValeSoAPartirDaQuantidade(String quantidade, String precoEsperado, boolean promocional) {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));
        portal.criarPromocao("Tomate", new BigDecimal("5.50"), hoje().minusDays(1), hoje().plusDays(5),
                new BigDecimal("20"), "caixa fechada");

        List<OfertaNaVitrine> ofertas = vitrine.ofertasDe(c.restaurante, "Tomate", new BigDecimal(quantidade));

        assertThat(ofertas).hasSize(1);
        PrecoVigente preco = ofertas.get(0).preco();
        assertThat(preco.preco()).isEqualByComparingTo(precoEsperado);
        assertThat(preco.promocional()).isEqualTo(promocional);
    }

    @Test
    void promocaoEncerradaVoltaParaOPrecoDeTabela() {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));
        portal.criarPromocao("Tomate", new BigDecimal("5.50"), hoje().minusDays(1), hoje().plusDays(5), null, null);
        portal.encerrarPromocao("Tomate", hoje().minusDays(1));

        List<OfertaNaVitrine> ofertas = vitrine.ofertasDe(c.restaurante, "Tomate", new BigDecimal("10"));

        assertThat(ofertas.get(0).preco().preco()).isEqualByComparingTo("6.90");
        assertThat(ofertas.get(0).preco().promocional()).isFalse();
    }

    @Test
    void restauranteNaoAbreCatalogoDeFornecedorQueNaoEntregaNaCidadeDele() {
        plataforma.sessao.logar(deManaus.id());
        portal.publicarPreco("Tambaqui", Unidade.KG, new BigDecimal("32.00"));

        falhaCom(Erro.CONTA_DE_FORNECEDOR_NAO_ENCONTRADA,
                () -> vitrine.catalogoDe(c.restaurante, deManaus.id()));
    }

    /**
     * A fronteira do fornecedor, como tipo: o que a vitrine devolve não carrega
     * contato nem nada do restaurante. O que o tipo não tem não vaza na tela.
     */
    @Test
    void oTipoDaVitrineNaoCarregaContatoDoFornecedor() {
        plataforma.sessao.logar(hortifruti.id());
        portal.publicarPreco("Tomate", Unidade.KG, new BigDecimal("6.90"));

        FornecedorNaVitrine naVitrine = vitrine.listar(c.restaurante).get(0);

        assertThat(naVitrine.nome()).isEqualTo("Hortifruti Boa Terra ME");
        assertThat(naVitrine.cidadeBase()).isEqualTo(ITAPETININGA);
        assertThat(naVitrine.produtosPublicados()).isEqualTo(1);
        assertThat(FornecedorNaVitrine.class.getRecordComponents())
                .noneMatch(componente -> componente.getName().contains("email")
                        || componente.getName().contains("telefone"));
    }
}
