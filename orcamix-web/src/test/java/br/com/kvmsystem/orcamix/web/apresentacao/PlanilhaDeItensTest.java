package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.cadastro.ItemParaImportar;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class PlanilhaDeItensTest {

    @Test
    void colaDoExcelComTabECabecalho() {
        PlanilhaDeItens.Leitura leitura = PlanilhaDeItens.ler("""
                Nome\tUnidade\tConsumo\tOnde fica\tCategoria
                Arroz agulhinha\tkg\t20\tDespensa\tGrãos
                Coentro\tMaço\t3,5\t\t

                Tomate\tCaixa\t10\tCâmara fria
                """);

        assertThat(leitura.problemas()).isEmpty();
        assertThat(leitura.itens())
                .extracting(ItemParaImportar::descricao, ItemParaImportar::unidade, ItemParaImportar::localEstoque,
                        ItemParaImportar::categoria)
                .containsExactly(
                        tuple("Arroz agulhinha", Unidade.KG, "Despensa", "Grãos"),
                        tuple("Coentro", Unidade.MACO, null, null),
                        tuple("Tomate", Unidade.CX, "Câmara fria", null));
        assertThat(leitura.itens().get(1).consumoSemanal()).isEqualByComparingTo("3.5");
    }

    @Test
    void digitadoComPontoEVirgulaEConsumoEmBrancoValeZero() {
        PlanilhaDeItens.Leitura leitura = PlanilhaDeItens.ler("Sal;KG;\r\nÓleo de soja ; litros ; 6");

        assertThat(leitura.problemas()).isEmpty();
        assertThat(leitura.itens()).extracting(ItemParaImportar::descricao, ItemParaImportar::unidade,
                        ItemParaImportar::consumoSemanal)
                .containsExactly(tuple("Sal", Unidade.KG, BigDecimal.ZERO),
                        tuple("Óleo de soja", Unidade.L, new BigDecimal("6")));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            ;kg;2                | Linha 1: falta o nome do item.
            Alho;;2              | Linha 1 (Alho): falta a unidade. Use kg, un, cx, L ou maço.
            Alho;pct;2           | Linha 1 (Alho): a unidade "pct" não existe. Use kg, un, cx, L ou maço.
            Alho;kg;1.000        | Linha 1 (Alho): o consumo "1.000" não é um número. Use vírgula para decimais, por exemplo 2,5, e escreva mil como 1000.
            Alho;kg;dois         | Linha 1 (Alho): o consumo "dois" não é um número. Use vírgula para decimais, por exemplo 2,5, e escreva mil como 1000.
            Alho;kg;-2           | Linha 1 (Alho): o consumo "-2" não é um número. Use vírgula para decimais, por exemplo 2,5, e escreva mil como 1000.
            """)
    void cadaLinhaComProblemaViraUmaFraseParaCorrigir(String linha, String problema) {
        PlanilhaDeItens.Leitura leitura = PlanilhaDeItens.ler(linha);

        assertThat(leitura.problemas()).containsExactly(problema);
    }

    @Test
    void apontaANumeracaoDaPlanilhaContandoAsLinhasEmBranco() {
        PlanilhaDeItens.Leitura leitura = PlanilhaDeItens.ler("Arroz;kg;20\n\nFeijão;quilo;10\nBatata;saco;5");

        assertThat(leitura.itens()).hasSize(2);
        assertThat(leitura.problemas()).containsExactly(
                "Linha 4 (Batata): a unidade \"saco\" não existe. Use kg, un, cx, L ou maço.");
    }

    @Test
    void vazioOuSoCabecalhoPedeOsItens() {
        assertThat(PlanilhaDeItens.ler("   \n").problemas()).hasSize(1);
        assertThat(PlanilhaDeItens.ler("Nome;Unidade;Consumo").problemas()).hasSize(1);
        assertThat(PlanilhaDeItens.ler(null).temProblema()).isTrue();
    }

    @Test
    void planilhaGrandeDemaisPedeParaColarEmPartes() {
        String linhas = "Item;kg;1\n".repeat(PlanilhaDeItens.MAXIMO_DE_LINHAS + 1);

        assertThat(PlanilhaDeItens.ler(linhas).problemas())
                .contains("A planilha passa de " + PlanilhaDeItens.MAXIMO_DE_LINHAS + " itens. Cole em partes.");
    }
}
