package br.com.kvmsystem.orcamix.application.importacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

class ImportacaoDePlanilhaTest {

    private final Cenario c = new Cenario().comCatalogo();

    private static LinhaDaPlanilha linha(String nome, Unidade unidade, String consumo, String quantidade) {
        return new LinhaDaPlanilha(nome, unidade, null, null, consumo == null ? null : dec(consumo),
                quantidade == null ? null : dec(quantidade));
    }

    private Contagem aberta() {
        return c.banco.contagens.findAberta(c.restaurante).orElseThrow();
    }

    private Item itemChamado(String nome) {
        return c.cadastroDeItens.listarTodos(c.restaurante).stream()
                .filter(item -> item.descricao().equals(nome)).findFirst().orElseThrow();
    }

    @Test
    void cadastraOsNovosELancaAsQuantidadesNumaContagemAberta() {
        PlanilhaImportada resultado = c.importacao.importar(c.restaurante, List.of(
                linha("Leite integral", Unidade.L, "12", "4"),
                linha("  ARROZ   agulhinha ", null, null, "13")), "João");

        assertThat(resultado.cadastrados()).containsExactly("Leite integral");
        assertThat(resultado.jaCadastrados()).containsExactly("Arroz agulhinha");
        assertThat(resultado.quantidadesLancadas()).isEqualTo(2);
        assertThat(resultado.avisos()).isEmpty();

        Item leite = itemChamado("Leite integral");
        assertThat(leite.unidade()).isEqualTo(Unidade.L);
        assertThat(leite.consumoSemanal()).isEqualByComparingTo("12");
        Contagem contagem = aberta();
        assertThat(resultado.contagem()).contains(contagem.id());
        assertThat(contagem.quantidadeContada(leite.id())).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("4"));
        assertThat(contagem.quantidadeContada(c.arroz)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("13"));
        assertThat(c.atividadesEmOrdem(c.restaurante)).extracting(a -> a.tipo())
                .contains(TipoDeAtividade.ITENS_IMPORTADOS, TipoDeAtividade.CONTAGEM_ABERTA,
                        TipoDeAtividade.QUANTIDADE_REGISTRADA);
    }

    @Test
    void usaAContagemQueJaEstaAberta() {
        ContagemId jaAberta = c.contagem.abrir(c.restaurante, "João");

        PlanilhaImportada resultado = c.importacao.importar(c.restaurante,
                List.of(linha("Arroz agulhinha", Unidade.KG, null, "9")), "João");

        assertThat(resultado.contagem()).contains(jaAberta);
        assertThat(aberta().quantidadeContada(c.arroz)).hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("9"));
    }

    @Test
    void semQuantidadeSoCadastraENaoAbreContagem() {
        PlanilhaImportada resultado = c.importacao.importar(c.restaurante,
                List.of(linha("Leite integral", Unidade.L, null, null)), "João");

        assertThat(resultado.contagem()).isEmpty();
        assertThat(c.banco.contagens.findAberta(c.restaurante)).isEmpty();
        assertThat(itemChamado("Leite integral").consumoSemanal()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    /** 3 caixas lançadas num item em quilo comprariam errado sem ninguém perceber. */
    @Test
    void unidadeDiferenteDoCadastroNaoLancaAQuantidade() {
        PlanilhaImportada resultado = c.importacao.importar(c.restaurante,
                List.of(linha("Tomate", Unidade.KG, null, "3")), "João");

        assertThat(resultado.quantidadesLancadas()).isZero();
        assertThat(resultado.avisos()).singleElement().asString().contains("Tomate", "kg", "cx");
        assertThat(resultado.contagem()).isEmpty();
    }

    @Test
    void itemNaListaDeUmFuncionarioRecebeAQuantidadePelaLista() {
        ContagemId contagem = c.contagem.abrir(c.restaurante, "João");
        c.listas.enviarLista(c.restaurante, contagem, c.maria, List.of(c.arroz));

        PlanilhaImportada resultado = c.importacao.importar(c.restaurante, List.of(
                linha("Arroz agulhinha", null, null, "5"), linha("Feijão carioca", null, null, "2")), "João");

        assertThat(resultado.quantidadesLancadas()).isEqualTo(1);
        assertThat(resultado.avisos()).singleElement().asString().contains("Arroz agulhinha", "funcionário");
        assertThat(aberta().quantidadeContada(c.arroz)).isEmpty();
        assertThat(aberta().quantidadeContada(c.feijao)).isPresent();
    }

    @Test
    void itemDesativadoNaoRecebeQuantidade() {
        c.cadastroDeItens.desativar(c.restaurante, c.sal);

        PlanilhaImportada resultado = c.importacao.importar(c.restaurante,
                List.of(linha("Sal", Unidade.KG, null, "2")), "João");

        assertThat(resultado.quantidadesLancadas()).isZero();
        assertThat(resultado.avisos()).singleElement().asString().contains("Sal", "desativado");
    }

    @Test
    void nomeRepetidoNaPlanilhaValeAPrimeiraLinha() {
        PlanilhaImportada resultado = c.importacao.importar(c.restaurante, List.of(
                linha("Leite integral", Unidade.L, null, "4"), linha("leite integral", Unidade.L, null, "9")), "João");

        assertThat(resultado.cadastrados()).containsExactly("Leite integral");
        assertThat(resultado.avisos()).singleElement().asString().contains("mais de uma vez");
        assertThat(aberta().quantidadeContada(itemChamado("Leite integral").id()))
                .hasValueSatisfying(q -> assertThat(q).isEqualByComparingTo("4"));
    }

    @Test
    void itemNovoSemUnidadeRecusaAPlanilhaInteira() {
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.importacao.importar(c.restaurante, List.of(
                linha("Leite integral", Unidade.L, null, "4"), linha("Ovos", null, null, "30")), "João"));

        assertThat(c.cadastroDeItens.listarTodos(c.restaurante)).extracting(Item::descricao)
                .doesNotContain("Leite integral", "Ovos");
        assertThat(c.banco.contagens.findAberta(c.restaurante)).isEmpty();
    }

    @Test
    void planilhaVaziaERecusada() {
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.importacao.importar(c.restaurante, List.of(), "João"));
    }
}
