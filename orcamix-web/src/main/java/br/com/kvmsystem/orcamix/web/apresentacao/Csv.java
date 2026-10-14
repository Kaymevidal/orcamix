package br.com.kvmsystem.orcamix.web.apresentacao;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Planilha para o Excel em português: ponto e vírgula entre colunas, aspas
 * quando precisa, e o BOM no começo para os acentos abrirem certo.
 *
 * <p>Nome de item e de fornecedor é texto digitado por alguém. Uma célula que
 * começa com {@code =}, {@code +}, {@code -} ou {@code @} vira fórmula ao abrir
 * no Excel — e fórmula pode chamar a internet ou um programa. Por isso ela
 * ganha um apóstrofo na frente e é lida como texto.
 */
public final class Csv {

    public static final String BOM = "\uFEFF";
    private static final String SEPARADOR = ";";

    private Csv() {
    }

    public static String linha(List<String> celulas) {
        return celulas.stream().map(Csv::celula).collect(Collectors.joining(SEPARADOR)) + "\r\n";
    }

    static String celula(String valor) {
        if (valor == null || valor.isEmpty()) {
            return "";
        }
        String seguro = pareceFormula(valor) ? "'" + valor : valor;
        if (seguro.contains(SEPARADOR) || seguro.contains("\"") || seguro.contains("\n") || seguro.contains("\r")) {
            return "\"" + seguro.replace("\"", "\"\"") + "\"";
        }
        return seguro;
    }

    private static boolean pareceFormula(String valor) {
        char primeiro = valor.charAt(0);
        return primeiro == '=' || primeiro == '+' || primeiro == '-' || primeiro == '@'
                || primeiro == '\t' || primeiro == '\r' || primeiro == '\n';
    }
}
