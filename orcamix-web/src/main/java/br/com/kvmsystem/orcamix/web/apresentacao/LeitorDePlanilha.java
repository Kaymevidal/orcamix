package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Transforma o arquivo enviado em linhas de texto, uma lista de células por
 * linha. Aceita Excel (.xlsx) e texto separado (.csv, .txt) — o .csv do Excel
 * brasileiro vem com ";" e em Windows-1252, o do Google Planilhas com "," e em
 * UTF-8. Número do Excel vira texto com vírgula ("12,5"), como se tivesse sido
 * digitado.
 */
public final class LeitorDePlanilha {

    /** Linhas lidas no máximo; a análise recusa acima de {@link AnaliseDePlanilha#MAXIMO_DE_LINHAS}. */
    static final int LIMITE_DE_LINHAS = 2_000;
    static final int LIMITE_DE_COLUNAS = 40;

    private LeitorDePlanilha() {
    }

    public static List<List<String>> ler(String nomeDoArquivo, byte[] conteudo) {
        if (conteudo == null || conteudo.length == 0) {
            throw new ErroDeAplicacao(Erro.PLANILHA_ILEGIVEL, "arquivo vazio");
        }
        String nome = nomeDoArquivo == null ? "" : nomeDoArquivo.toLowerCase(Locale.ROOT);
        byte[] inicio = Arrays.copyOf(conteudo, Math.min(conteudo.length, 8));
        if (ReadableWorkbook.isOOXMLZipHeader(inicio)) {
            return lerExcel(conteudo);
        }
        if (ReadableWorkbook.isOLE2Header(inicio) || nome.endsWith(".xls")) {
            throw new ErroDeAplicacao(Erro.PLANILHA_ILEGIVEL, "formato .xls antigo: " + nomeDoArquivo);
        }
        if (nome.endsWith(".xlsx")) {
            throw new ErroDeAplicacao(Erro.PLANILHA_ILEGIVEL, ".xlsx corrompido: " + nomeDoArquivo);
        }
        return lerTexto(decodificar(conteudo));
    }

    private static List<List<String>> lerExcel(byte[] conteudo) {
        try (ReadableWorkbook livro = new ReadableWorkbook(new ByteArrayInputStream(conteudo));
             Stream<Row> linhas = livro.getFirstSheet().openStream()) {
            List<List<String>> resultado = new ArrayList<>();
            Iterator<Row> iterador = linhas.iterator();
            while (iterador.hasNext() && resultado.size() < LIMITE_DE_LINHAS) {
                Row linha = iterador.next();
                List<String> celulas = new ArrayList<>();
                for (int i = 0; i < Math.min(linha.getCellCount(), LIMITE_DE_COLUNAS); i++) {
                    celulas.add(texto(linha.getCell(i)));
                }
                resultado.add(celulas);
            }
            return resultado;
        } catch (IOException | RuntimeException e) {
            throw new ErroDeAplicacao(Erro.PLANILHA_ILEGIVEL, "xlsx: " + e.getClass().getSimpleName());
        }
    }

    private static String texto(Cell celula) {
        if (celula == null) {
            return "";
        }
        return switch (celula.getType()) {
            case NUMBER -> comVirgula(celula.asNumber());
            case STRING -> celula.asString();
            case BOOLEAN -> String.valueOf(celula.asBoolean());
            case FORMULA -> {
                String valor = celula.getRawValue();
                yield valor != null && valor.matches("-?\\d+(\\.\\d+)?") ? comVirgula(new BigDecimal(valor))
                        : valor == null ? "" : valor;
            }
            default -> "";
        };
    }

    /** "1.234" viraria ambíguo para quem lê: no Excel o ponto é sempre o decimal. */
    private static String comVirgula(BigDecimal numero) {
        return numero.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String decodificar(byte[] conteudo) {
        int inicio = conteudo.length >= 3 && (conteudo[0] & 0xFF) == 0xEF && (conteudo[1] & 0xFF) == 0xBB
                && (conteudo[2] & 0xFF) == 0xBF ? 3 : 0;
        ByteBuffer bytes = ByteBuffer.wrap(conteudo, inicio, conteudo.length - inicio);
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(bytes).toString();
        } catch (CharacterCodingException naoEUtf8) {
            return new String(conteudo, inicio, conteudo.length - inicio, Charset.forName("windows-1252"));
        }
    }

    /** Separador: o que mais aparece fora de aspas na primeira linha com conteúdo (tab, ";" ou ","). */
    static List<List<String>> lerTexto(String texto) {
        String primeira = texto.lines().filter(l -> !l.isBlank()).findFirst().orElse("");
        char separador = escolherSeparador(primeira);
        List<List<String>> linhas = new ArrayList<>();
        List<String> atual = new ArrayList<>();
        StringBuilder celula = new StringBuilder();
        boolean entreAspas = false;
        for (int i = 0; i < texto.length() && linhas.size() < LIMITE_DE_LINHAS; i++) {
            char ch = texto.charAt(i);
            if (entreAspas) {
                if (ch == '"' && i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                    celula.append('"');
                    i++;
                } else if (ch == '"') {
                    entreAspas = false;
                } else {
                    celula.append(ch);
                }
            } else if (ch == '"' && celula.isEmpty()) {
                entreAspas = true;
            } else if (ch == separador) {
                adicionar(atual, celula);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
                    i++;
                }
                adicionar(atual, celula);
                linhas.add(atual);
                atual = new ArrayList<>();
            } else {
                celula.append(ch);
            }
        }
        if (!celula.isEmpty() || !atual.isEmpty()) {
            adicionar(atual, celula);
            linhas.add(atual);
        }
        return linhas;
    }

    private static void adicionar(List<String> linha, StringBuilder celula) {
        if (linha.size() < LIMITE_DE_COLUNAS) {
            linha.add(celula.toString());
        }
        celula.setLength(0);
    }

    private static char escolherSeparador(String linha) {
        int tabs = 0;
        int pontoEVirgula = 0;
        int virgulas = 0;
        boolean entreAspas = false;
        for (char ch : linha.toCharArray()) {
            if (ch == '"') {
                entreAspas = !entreAspas;
            } else if (!entreAspas) {
                switch (ch) {
                    case '\t' -> tabs++;
                    case ';' -> pontoEVirgula++;
                    case ',' -> virgulas++;
                    default -> {
                    }
                }
            }
        }
        if (tabs > 0 && tabs >= pontoEVirgula && tabs >= virgulas) {
            return '\t';
        }
        return pontoEVirgula >= virgulas && pontoEVirgula > 0 ? ';' : (virgulas > 0 ? ',' : ';');
    }
}
