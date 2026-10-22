package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeitorDePlanilhaTest {

    private static byte[] excel() throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Workbook livro = new Workbook(saida, "OrcaMix", "1.0");
        Worksheet aba = livro.newWorksheet("Estoque");
        aba.value(0, 0, "Produto");
        aba.value(0, 1, "Quantidade");
        aba.value(0, 2, "Unidade");
        aba.value(1, 0, "Arroz agulhinha");
        aba.value(1, 1, new BigDecimal("12.5"));
        aba.value(1, 2, "kg");
        aba.value(2, 0, "Sal");
        aba.value(2, 1, new BigDecimal("1.234"));
        aba.value(2, 2, "kg");
        aba.value(3, 0, "Ovos");
        aba.value(3, 1, 30);
        livro.newWorksheet("Outra aba").value(0, 0, "não é lida");
        livro.finish();
        return saida.toByteArray();
    }

    @Test
    void excelViraTextoComNumeroComVirgula() throws IOException {
        List<List<String>> linhas = LeitorDePlanilha.ler("estoque.xlsx", excel());

        assertThat(linhas).hasSize(4);
        assertThat(linhas.get(0)).containsExactly("Produto", "Quantidade", "Unidade");
        assertThat(linhas.get(1)).containsExactly("Arroz agulhinha", "12,5", "kg");
        // no Excel o ponto é sempre o decimal: 1.234 é um vírgula dois três quatro, não mil
        assertThat(linhas.get(2)).containsExactly("Sal", "1,234", "kg");
        assertThat(linhas.get(3)).startsWith("Ovos", "30");
    }

    @Test
    void reconheceOExcelPeloConteudoMesmoComNomeErrado() throws IOException {
        assertThat(LeitorDePlanilha.ler("estoque.csv", excel()).getFirst()).startsWith("Produto");
    }

    @Test
    void csvDoExcelBrasileiroComPontoEVirgulaEmWindows1252() {
        byte[] conteudo = "Produto;Qtd;Und\r\nFeijão;3,5;kg\r\n\"Coentro; maço\";2;maço\r\n"
                .getBytes(Charset.forName("windows-1252"));

        List<List<String>> linhas = LeitorDePlanilha.ler("estoque.csv", conteudo);

        assertThat(linhas).containsExactly(
                List.of("Produto", "Qtd", "Und"),
                List.of("Feijão", "3,5", "kg"),
                List.of("Coentro; maço", "2", "maço"));
    }

    @Test
    void csvDoGooglePlanilhasComVirgulaUtf8EBom() {
        byte[] semBom = "Produto,Qtd\nTomate,\"7,7\"\n\"Pão \"\"francês\"\"\",40\n".getBytes(StandardCharsets.UTF_8);
        byte[] conteudo = new byte[semBom.length + 3];
        conteudo[0] = (byte) 0xEF;
        conteudo[1] = (byte) 0xBB;
        conteudo[2] = (byte) 0xBF;
        System.arraycopy(semBom, 0, conteudo, 3, semBom.length);

        List<List<String>> linhas = LeitorDePlanilha.ler("estoque.csv", conteudo);

        assertThat(linhas).containsExactly(
                List.of("Produto", "Qtd"),
                List.of("Tomate", "7,7"),
                List.of("Pão \"francês\"", "40"));
    }

    @Test
    void textoColadoComTab() {
        List<List<String>> linhas = LeitorDePlanilha.ler("itens.txt",
                "Item\tUnidade\nArroz\tkg".getBytes(StandardCharsets.UTF_8));

        assertThat(linhas).containsExactly(List.of("Item", "Unidade"), List.of("Arroz", "kg"));
    }

    @Test
    void xlsAntigoEArquivoVazioTemMensagemEmPortugues() {
        byte[] ole2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};

        assertThatThrownBy(() -> LeitorDePlanilha.ler("estoque.xls", ole2))
                .isInstanceOfSatisfying(ErroDeAplicacao.class, e -> assertThat(e.erro()).isEqualTo(Erro.PLANILHA_ILEGIVEL));
        assertThatThrownBy(() -> LeitorDePlanilha.ler("estoque.csv", new byte[0]))
                .isInstanceOfSatisfying(ErroDeAplicacao.class, e -> assertThat(e.erro()).isEqualTo(Erro.PLANILHA_ILEGIVEL));
    }

    @Test
    void xlsxCorrompidoNaoViraStacktrace() {
        byte[] quebrado = {0x50, 0x4B, 0x03, 0x04, 0x00, 0x00, 0x00, 0x00, 0x01, 0x02};

        assertThatThrownBy(() -> LeitorDePlanilha.ler("estoque.xlsx", quebrado))
                .isInstanceOfSatisfying(ErroDeAplicacao.class, e -> assertThat(e.erro()).isEqualTo(Erro.PLANILHA_ILEGIVEL));
    }
}
