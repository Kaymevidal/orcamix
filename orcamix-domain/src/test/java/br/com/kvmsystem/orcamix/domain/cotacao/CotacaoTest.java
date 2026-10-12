package br.com.kvmsystem.orcamix.domain.cotacao;

import br.com.kvmsystem.orcamix.domain.comparacao.OfertaItem;
import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.necessidade.Necessidade;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class CotacaoTest {

    private static final Instant AGORA = Instant.parse("2026-10-11T22:00:00Z");
    private static final Instant PRAZO = AGORA.plus(2, ChronoUnit.DAYS);

    private final Item tomate = Item.novo("Tomate", Unidade.CX, new BigDecimal("10"));
    private final Item arroz = Item.novo("Arroz", Unidade.KG, new BigDecimal("20"));
    private final Item feijao = Item.novo("Feijão", Unidade.KG, new BigDecimal("10"));
    private final FornecedorId ceasa = FornecedorId.novo();
    private final FornecedorId atacado = FornecedorId.novo();

    /** Tomate 2,3 cx e arroz 7 kg a comprar; Ceasa vende tomate avulso, Atacado vende tomate de 4 em 4 e arroz em saco de 5. */
    private Cotacao rodada() {
        return montar().cotacao().orElseThrow();
    }

    private MontagemCotacao montar() {
        List<Necessidade> necessidades = List.of(
                new Necessidade(tomate, new BigDecimal("7.7"), new BigDecimal("2.3")),
                new Necessidade(arroz, new BigDecimal("13"), new BigDecimal("7")),
                new Necessidade(feijao, BigDecimal.ZERO, new BigDecimal("10")));
        List<FornecedorItem> catalogo = List.of(
                new FornecedorItem(ceasa, tomate.id(), null, BigDecimal.ONE),
                new FornecedorItem(atacado, tomate.id(), "TOM", new BigDecimal("4")),
                new FornecedorItem(atacado, arroz.id(), "ARR5", new BigDecimal("5")));
        return Cotacao.montar(ContagemId.novo(), necessidades, catalogo, AGORA, PRAZO);
    }

    @Test
    void montaUmaParteParaCadaFornecedorComAEmbalagemDele() {
        MontagemCotacao montagem = montar();
        Cotacao cotacao = montagem.cotacao().orElseThrow();

        assertThat(cotacao.status()).isEqualTo(StatusCotacao.RASCUNHO);
        assertThat(cotacao.fornecedores()).extracting(CotacaoFornecedor::fornecedor).containsExactly(ceasa, atacado);
        assertThat(cotacao.fornecedor(ceasa).orElseThrow().itens())
                .extracting(CotacaoItem::item, i -> i.quantidadeSolicitada().toPlainString())
                .containsExactly(tuple(tomate.id(), "3"));
        assertThat(cotacao.fornecedor(atacado).orElseThrow().itens())
                .extracting(CotacaoItem::item, i -> i.quantidadeSolicitada().toPlainString())
                .containsExactly(tuple(tomate.id(), "4"), tuple(arroz.id(), "10"));
        assertThat(cotacao.itens()).containsExactly(tomate.id(), arroz.id());
        assertThat(montagem.itensSemFornecedor()).containsExactly(feijao);
    }

    @Test
    void semNenhumFornecedorNaoHaCotacao() {
        MontagemCotacao montagem = Cotacao.montar(ContagemId.novo(),
                List.of(new Necessidade(feijao, BigDecimal.ZERO, BigDecimal.TEN)), List.of(), AGORA, PRAZO);

        assertThat(montagem.cotacao()).isEmpty();
        assertThat(montagem.itensSemFornecedor()).containsExactly(feijao);
    }

    @Test
    void fornecedorSemItemDaRodadaNaoEntra() {
        FornecedorId acougue = FornecedorId.novo();
        MontagemCotacao montagem = Cotacao.montar(ContagemId.novo(),
                List.of(new Necessidade(arroz, BigDecimal.ZERO, BigDecimal.TEN)),
                List.of(new FornecedorItem(acougue, ItemId.novo(), null, BigDecimal.ONE),
                        new FornecedorItem(atacado, arroz.id(), null, BigDecimal.ONE)),
                AGORA, PRAZO);

        assertThat(montagem.cotacao().orElseThrow().fornecedores())
                .extracting(CotacaoFornecedor::fornecedor).containsExactly(atacado);
    }

    @Test
    void prazoPrecisaSerDepoisDaAbertura() {
        assertThatThrownBy(() -> Cotacao.montar(ContagemId.novo(),
                List.of(new Necessidade(arroz, BigDecimal.ZERO, BigDecimal.TEN)),
                List.of(new FornecedorItem(atacado, arroz.id(), null, BigDecimal.ONE)), AGORA, AGORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void envioGravaOTokenDeCadaFornecedor() {
        Cotacao cotacao = rodada();

        cotacao.registrarEnvio(Map.of(ceasa, "tok-ceasa", atacado, "tok-atacado"));

        assertThat(cotacao.status()).isEqualTo(StatusCotacao.ENVIADA);
        assertThat(cotacao.fornecedor(ceasa).orElseThrow().token()).contains("tok-ceasa");
        assertThatThrownBy(() -> cotacao.registrarEnvio(Map.of(ceasa, "x", atacado, "y")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void envioSemTokenDeAlgumFornecedorERejeitado() {
        Cotacao cotacao = rodada();

        assertThatThrownBy(() -> cotacao.registrarEnvio(Map.of(ceasa, "tok-ceasa")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(cotacao.status()).isEqualTo(StatusCotacao.RASCUNHO);
    }

    @Test
    void respostaGravaPrecoEDisponibilidade() {
        Cotacao cotacao = enviada();
        Instant quando = AGORA.plus(3, ChronoUnit.HOURS);

        cotacao.registrarResposta(atacado, List.of(
                RespostaItem.comPreco(tomate.id(), new BigDecimal("42.00")),
                RespostaItem.indisponivel(arroz.id())), quando);

        assertThat(cotacao.status()).isEqualTo(StatusCotacao.PARCIAL);
        assertThat(cotacao.quantidadeQueResponderam()).isEqualTo(1);
        CotacaoFornecedor parte = cotacao.fornecedor(atacado).orElseThrow();
        assertThat(parte.respondidaEm()).contains(quando);
        assertThat(parte.itens()).extracting(CotacaoItem::situacao)
                .containsExactly(SituacaoOferta.COTADA, SituacaoOferta.INDISPONIVEL);
    }

    @Test
    void novaRespostaSubstituiAAnterior() {
        Cotacao cotacao = enviada();
        cotacao.registrarResposta(ceasa, List.of(RespostaItem.indisponivel(tomate.id())), AGORA.plusSeconds(60));

        cotacao.registrarResposta(ceasa, List.of(RespostaItem.comPreco(tomate.id(), new BigDecimal("40"))),
                AGORA.plusSeconds(120));

        CotacaoItem item = cotacao.fornecedor(ceasa).orElseThrow().itens().getFirst();
        assertThat(item.situacao()).isEqualTo(SituacaoOferta.COTADA);
        assertThat(item.precoUnitario()).isEqualByComparingTo("40");
    }

    @Test
    void respostaParaItemNaoPedidoERejeitada() {
        Cotacao cotacao = enviada();

        assertThatThrownBy(() -> cotacao.registrarResposta(ceasa,
                List.of(RespostaItem.comPreco(arroz.id(), BigDecimal.ONE)), AGORA.plusSeconds(60)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoRecebeRespostaAntesDeEnviarNemDepoisDeFechar() {
        Cotacao rascunho = rodada();
        assertThatThrownBy(() -> rascunho.registrarResposta(ceasa, List.of(), AGORA))
                .isInstanceOf(IllegalStateException.class);

        Cotacao fechada = enviada();
        fechada.fechar();
        assertThatThrownBy(() -> fechada.registrarResposta(ceasa, List.of(), AGORA))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void ofertasUsamOUltimoPrecoParaQuemNaoRespondeu() {
        Cotacao cotacao = enviada();
        cotacao.registrarResposta(atacado, List.of(
                RespostaItem.comPreco(tomate.id(), new BigDecimal("42.00")),
                RespostaItem.indisponivel(arroz.id())), AGORA.plusSeconds(60));

        List<OfertaItem> ofertas = cotacao.ofertas((item, fornecedor) ->
                fornecedor.equals(ceasa) ? Optional.of(new BigDecimal("39.90")) : Optional.empty());

        assertThat(ofertas)
                .extracting(OfertaItem::item, OfertaItem::fornecedor, OfertaItem::situacao, OfertaItem::precoUnitario)
                .containsExactly(
                        tuple(tomate.id(), ceasa, SituacaoOferta.SEM_RESPOSTA, new BigDecimal("39.90")),
                        tuple(tomate.id(), atacado, SituacaoOferta.COTADA, new BigDecimal("42.00")),
                        tuple(arroz.id(), atacado, SituacaoOferta.INDISPONIVEL, null));
    }

    @Test
    void escolhaManualSoComQuemRecebeuOItem() {
        Cotacao cotacao = enviada();

        cotacao.escolherFornecedor(tomate.id(), ceasa);
        assertThat(cotacao.escolhasManuais()).containsEntry(tomate.id(), ceasa);

        assertThatThrownBy(() -> cotacao.escolherFornecedor(arroz.id(), ceasa))
                .isInstanceOf(IllegalArgumentException.class);

        cotacao.desfazerEscolha(tomate.id());
        assertThat(cotacao.escolhasManuais()).isEmpty();
    }

    @Test
    void cotacaoFechadaNaoAceitaTroca() {
        Cotacao cotacao = enviada();
        cotacao.fechar();

        assertThat(cotacao.status().emAndamento()).isFalse();
        assertThatThrownBy(() -> cotacao.escolherFornecedor(tomate.id(), ceasa)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(cotacao::fechar).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rascunhoPodeFecharParaPedidoManualSemInternet() {
        Cotacao cotacao = rodada();

        cotacao.fechar();

        assertThat(cotacao.status()).isEqualTo(StatusCotacao.FECHADA);
    }

    @Test
    void linkDoFornecedorEncontraAParteDele() {
        Cotacao cotacao = enviada();

        assertThat(cotacao.fornecedorPorToken("tok-ceasa")).hasValueSatisfying(
                parte -> assertThat(parte.fornecedor()).isEqualTo(ceasa));
        assertThat(cotacao.fornecedorPorToken("tok-inexistente")).isEmpty();
        assertThat(rodada().fornecedorPorToken("tok-ceasa")).isEmpty();
    }

    @Test
    void linkExpiraNoPrazoSemExcecao() {
        Cotacao cotacao = enviada();

        assertThat(cotacao.recebendoRespostas(PRAZO)).isTrue();
        assertThat(cotacao.recebendoRespostas(PRAZO.plusSeconds(1))).isFalse();
        cotacao.registrarResposta(ceasa, List.of(RespostaItem.indisponivel(tomate.id())), PRAZO);
        assertThatThrownBy(() -> cotacao.registrarResposta(ceasa,
                List.of(RespostaItem.indisponivel(tomate.id())), PRAZO.plusSeconds(1)))
                .isInstanceOf(IllegalStateException.class);
    }

    private Cotacao enviada() {
        Cotacao cotacao = rodada();
        cotacao.registrarEnvio(Map.of(ceasa, "tok-ceasa", atacado, "tok-atacado"));
        return cotacao;
    }
}
