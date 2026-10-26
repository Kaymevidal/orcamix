package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.importacao.LinhaDaPlanilha;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.web.apresentacao.AnaliseDePlanilha.Campo;
import br.com.kvmsystem.orcamix.web.apresentacao.AnaliseDePlanilha.Linha;
import br.com.kvmsystem.orcamix.web.apresentacao.AnaliseDePlanilha.Resultado;
import br.com.kvmsystem.orcamix.web.apresentacao.AnaliseDePlanilha.Situacao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class AnaliseDePlanilhaTest {

    private static List<List<String>> planilha(String... linhas) {
        List<List<String>> celulas = new ArrayList<>();
        for (String linha : linhas) {
            celulas.add(Arrays.asList(linha.split("\\|", -1)));
        }
        return celulas;
    }

    private static Resultado analisar(String... linhas) {
        return AnaliseDePlanilha.analisar(planilha(linhas), Map.of());
    }

    @Test
    void reconheceAsColunasPeloNomeEmQualquerOrdem() {
        Resultado resultado = analisar(
                "Código|Produto|Qtd. contada|Und.|Consumo semanal|Setor|Preço",
                "001|Arroz agulhinha|12|kg|20|Despensa|5,50",
                "002|Óleo de soja|4,5|Litros||Despensa|8,90");

        assertThat(resultado.semCabecalho()).isFalse();
        assertThat(resultado.colunas()).extracting(c -> c.cabecalho(), c -> c.campo())
                .containsExactly(
                        tuple("Código", Optional.empty()),
                        tuple("Produto", Optional.of(Campo.NOME)),
                        tuple("Qtd. contada", Optional.of(Campo.QUANTIDADE)),
                        tuple("Und.", Optional.of(Campo.UNIDADE)),
                        tuple("Consumo semanal", Optional.of(Campo.CONSUMO)),
                        tuple("Setor", Optional.of(Campo.LOCAL)),
                        tuple("Preço", Optional.empty()));
        assertThat(resultado.linhas()).extracting(Linha::nome, Linha::unidade, Linha::situacao)
                .containsExactly(tuple("Arroz agulhinha", Unidade.KG, Situacao.NOVO),
                        tuple("Óleo de soja", Unidade.L, Situacao.NOVO));
        assertThat(resultado.linhas().get(1).quantidade()).isEqualByComparingTo("4.5");
        assertThat(resultado.linhas().get(0).consumo()).isEqualByComparingTo("20");
        assertThat(resultado.linhas().get(0).local()).isEqualTo("Despensa");
    }

    @ParameterizedTest(name = "\"{0}\" → {1}")
    @CsvSource({
            "Produto, NOME", "Descrição do item, NOME", "Insumo, NOME",
            "Quantidade, QUANTIDADE", "Estoque atual, QUANTIDADE", "Saldo, QUANTIDADE", "QTDE, QUANTIDADE",
            "Consumo por semana, CONSUMO", "Quantidade consumida por semana, CONSUMO", "Média semanal, CONSUMO",
            "Unidade de medida, UNIDADE", "UN, UNIDADE",
            "Onde fica, LOCAL", "Grupo, CATEGORIA",
    })
    void sinonimosDeCabecalho(String titulo, Campo esperado) {
        assertThat(AnaliseDePlanilha.reconhecer(titulo)).contains(esperado);
    }

    /** "Estoque mínimo" é um limite, não o que foi contado: usar como contagem compraria errado. */
    @ParameterizedTest
    @CsvSource({"Estoque mínimo", "Preço unitário", "Valor total", "Código"})
    void colunasQueNuncaSaoAQuantidade(String titulo) {
        assertThat(AnaliseDePlanilha.reconhecer(titulo)).isEmpty();
    }

    @ParameterizedTest(name = "\"{0}\" → {1} ({2})")
    @CsvSource({
            "Tomate (cx), Tomate, CX",
            "Tomate [Caixa], Tomate, CX",
            "Coentro - maço, Coentro, MACO",
            "Óleo de soja L, Óleo de soja L, L",
            "Alface und, Alface und, UN",
    })
    void semColunaDeUnidadeDeduzPeloNome(String nomeNaPlanilha, String nome, Unidade unidade) {
        Linha linha = analisar("Produto|Quantidade", nomeNaPlanilha + "|3").linhas().getFirst();

        assertThat(linha.situacao()).isEqualTo(Situacao.NOVO);
        assertThat(linha.nome()).isEqualTo(nome);
        assertThat(linha.unidade()).isEqualTo(unidade);
        assertThat(linha.observacao()).contains("deduzida");
    }

    /** "Arroz 5kg" é o saco de 5 kg: contar 3 sacos como 3 kg compraria errado. Melhor perguntar. */
    @Test
    void unidadeGrudadaNumNumeroNaoEDeduzida() {
        Linha linha = analisar("Produto|Quantidade", "Arroz 5kg|3").linhas().getFirst();

        assertThat(linha.situacao()).isEqualTo(Situacao.COM_PROBLEMA);
        assertThat(linha.observacao()).contains("Falta a unidade");
    }

    @Test
    void unidadeQueOOrcamixNaoTemExplicaComoConverter() {
        Linha linha = analisar("Produto|Unidade|Quantidade", "Fermento|g|500").linhas().getFirst();

        assertThat(linha.situacao()).isEqualTo(Situacao.COM_PROBLEMA);
        assertThat(linha.observacao()).contains("\"g\"", "0,5 kg");
    }

    @Test
    void numeroAmbiguoOuTextoFicaDeFora() {
        Resultado resultado = analisar("Produto|Unidade|Quantidade", "Sal|kg|1.000", "Açúcar|kg|muito");

        assertThat(resultado.linhas()).extracting(Linha::situacao)
                .containsOnly(Situacao.COM_PROBLEMA);
        assertThat(resultado.linhas().getFirst().observacao()).contains("1.000", "1000");
    }

    @Test
    void itemJaCadastradoNaoPrecisaDeUnidadeEAvisaQuandoAUnidadeNaoBate() {
        Resultado resultado = AnaliseDePlanilha.analisar(planilha(
                "Produto|Unidade|Quantidade",
                "arroz agulhinha||13",
                "Tomate|kg|3",
                "Feijão carioca||"), Map.of(
                "arroz agulhinha", Unidade.KG, "tomate", Unidade.CX, "feijão carioca", Unidade.KG));

        assertThat(resultado.linhas()).extracting(Linha::situacao).containsOnly(Situacao.JA_CADASTRADO);
        assertThat(resultado.linhas().get(0).observacao()).isNull();
        assertThat(resultado.linhas().get(1).observacao()).contains("kg", "cx", "não vai ser lançada");
        assertThat(resultado.linhas().get(2).observacao()).contains("fica como está");
        // a do tomate não conta: está em kg na planilha e em cx no cadastro
        assertThat(resultado.comQuantidade()).isEqualTo(1);
    }

    @Test
    void linhaSemNomeERepetidaFicamDeForaComOMotivo() {
        Resultado resultado = analisar("Produto|Unidade", "Arroz|kg", "|kg", "ARROZ|kg", "", "Feijão|kg");

        assertThat(resultado.linhas()).extracting(Linha::numero, Linha::situacao).containsExactly(
                tuple(2, Situacao.NOVO), tuple(3, Situacao.COM_PROBLEMA), tuple(4, Situacao.COM_PROBLEMA),
                tuple(6, Situacao.NOVO));
        assertThat(resultado.linhas().get(2).observacao()).contains("linha 2");
        assertThat(resultado.podeImportar()).isTrue();
    }

    @Test
    void cabecalhoDepoisDeLinhasDeTituloAindaEAchado() {
        Resultado resultado = analisar("Estoque do Bistrô", "Outubro de 2026", "", "Item|Qtd|Un", "Arroz|12|kg");

        assertThat(resultado.semCabecalho()).isFalse();
        assertThat(resultado.linhas()).singleElement().extracting(Linha::numero, Linha::nome)
                .containsExactly(5, "Arroz");
    }

    @Test
    void semCabecalhoLeNaOrdemDoColar() {
        Resultado resultado = analisar("Arroz agulhinha|kg|20|Despensa|Grãos");

        assertThat(resultado.semCabecalho()).isTrue();
        Linha linha = resultado.linhas().getFirst();
        assertThat(linha.unidade()).isEqualTo(Unidade.KG);
        assertThat(linha.consumo()).isEqualByComparingTo("20");
        assertThat(linha.categoria()).isEqualTo("Grãos");
        assertThat(linha.quantidade()).isNull();
    }

    @Test
    void maisDe500ProdutosERecusada() {
        String[] linhas = new String[502];
        linhas[0] = "Produto|Unidade";
        for (int i = 1; i < linhas.length; i++) {
            linhas[i] = "Item " + i + "|un";
        }

        Resultado resultado = analisar(linhas);

        assertThat(resultado.problemasGerais()).singleElement().asString().contains("500");
        assertThat(resultado.podeImportar()).isFalse();
    }

    @Test
    void planilhaSemProdutoNaoPodeSerImportada() {
        Resultado resultado = analisar("Produto|Unidade", "", "");

        assertThat(resultado.podeImportar()).isFalse();
        assertThat(resultado.problemasGerais()).isNotEmpty();
    }

    @Test
    void aConfirmacaoDevolveSoAsLinhasQueEntram() {
        Resultado resultado = analisar(
                "Produto|Unidade|Quantidade|Consumo|Local|Categoria",
                "Arroz\tagulhinha|kg|12,5|20|Despensa|Grãos",
                "Ovos caipira||3|||",
                "Coentro|maço||3|Câmara|");

        List<LinhaDaPlanilha> linhas = AnaliseDePlanilha.lerConfirmacao(resultado.dadosParaConfirmar());

        assertThat(linhas).extracting(LinhaDaPlanilha::descricao, LinhaDaPlanilha::unidade,
                        LinhaDaPlanilha::localEstoque, LinhaDaPlanilha::categoria)
                .containsExactly(tuple("Arroz agulhinha", Unidade.KG, "Despensa", "Grãos"),
                        tuple("Coentro", Unidade.MACO, "Câmara", null));
        assertThat(linhas.get(0).quantidadeContada()).isEqualByComparingTo("12.5");
        assertThat(linhas.get(0).consumoSemanal()).isEqualByComparingTo("20");
        assertThat(linhas.get(1).quantidadeContada()).isNull();
    }

    /** O texto da confirmação volta do navegador: alterado à mão, é recusado. */
    @ParameterizedTest
    @ValueSource(strings = {
            "Arroz\tKG\t20\t12",
            "Arroz\tQUILO\t20\t12\t\t",
            "Arroz\tKG\t20\t-3\t\t",
            "\tKG\t20\t12\t\t",
            "Arroz\tKG\tvinte\t12\t\t",
            "",
    })
    void confirmacaoAlteradaERecusada(String dados) {
        assertThatThrownBy(() -> AnaliseDePlanilha.lerConfirmacao(dados)).isInstanceOf(ErroDeAplicacao.class);
    }
}
