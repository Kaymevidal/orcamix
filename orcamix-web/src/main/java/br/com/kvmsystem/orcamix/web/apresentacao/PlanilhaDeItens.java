package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.cadastro.ItemParaImportar;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lê o texto colado da planilha (Excel, Google Planilhas ou digitado com ";"):
 * uma linha por item, nas colunas nome, unidade, consumo por semana, onde fica
 * e categoria — as duas últimas opcionais. Cada linha com problema vira uma
 * frase para o usuário corrigir; nenhuma é descartada em silêncio.
 */
public final class PlanilhaDeItens {

    public static final int MAXIMO_DE_LINHAS = 500;

    /** @param problemas uma frase por linha recusada; vazia quando tudo pode ser cadastrado */
    public record Leitura(List<ItemParaImportar> itens, List<String> problemas) {

        public Leitura {
            itens = List.copyOf(itens);
            problemas = List.copyOf(problemas);
        }

        public boolean temProblema() {
            return !problemas.isEmpty();
        }
    }

    private static final Set<String> CABECALHOS = Set.of("nome", "item", "itens", "produto", "descricao");

    private static final Map<String, Unidade> UNIDADES = Map.ofEntries(
            Map.entry("kg", Unidade.KG), Map.entry("quilo", Unidade.KG), Map.entry("quilos", Unidade.KG),
            Map.entry("kilo", Unidade.KG), Map.entry("quilograma", Unidade.KG),
            Map.entry("un", Unidade.UN), Map.entry("und", Unidade.UN), Map.entry("unid", Unidade.UN),
            Map.entry("unidade", Unidade.UN), Map.entry("unidades", Unidade.UN),
            Map.entry("cx", Unidade.CX), Map.entry("caixa", Unidade.CX), Map.entry("caixas", Unidade.CX),
            Map.entry("l", Unidade.L), Map.entry("lt", Unidade.L), Map.entry("litro", Unidade.L),
            Map.entry("litros", Unidade.L),
            Map.entry("maco", Unidade.MACO), Map.entry("macos", Unidade.MACO));

    private PlanilhaDeItens() {
    }

    public static Leitura ler(String texto) {
        List<ItemParaImportar> itens = new ArrayList<>();
        List<String> problemas = new ArrayList<>();
        String[] linhas = texto == null ? new String[0] : texto.split("\\R");
        int preenchidas = 0;
        for (int i = 0; i < linhas.length; i++) {
            String linha = linhas[i];
            if (linha.isBlank()) {
                continue;
            }
            preenchidas++;
            if (preenchidas > MAXIMO_DE_LINHAS) {
                problemas.add("A planilha passa de " + MAXIMO_DE_LINHAS + " itens. Cole em partes.");
                break;
            }
            String[] colunas = linha.split(linha.contains("\t") ? "\t" : ";", -1);
            if (preenchidas == 1 && CABECALHOS.contains(semAcento(colunas[0]))) {
                continue;
            }
            lerLinha(i + 1, colunas, itens, problemas);
        }
        if (itens.isEmpty() && problemas.isEmpty()) {
            problemas.add("Nenhum item encontrado. Cole uma linha por item: nome, unidade e consumo por semana.");
        }
        return new Leitura(itens, problemas);
    }

    private static void lerLinha(int numero, String[] colunas, List<ItemParaImportar> itens, List<String> problemas) {
        String nome = coluna(colunas, 0);
        if (nome == null) {
            problemas.add("Linha " + numero + ": falta o nome do item.");
            return;
        }
        String unidadeDigitada = coluna(colunas, 1);
        Unidade unidade = unidadeDigitada == null ? null : UNIDADES.get(semAcento(unidadeDigitada));
        if (unidade == null) {
            problemas.add("Linha " + numero + " (" + nome + "): "
                    + (unidadeDigitada == null ? "falta a unidade" : "a unidade \"" + unidadeDigitada + "\" não existe")
                    + ". Use kg, un, cx, L ou maço.");
            return;
        }
        BigDecimal consumo;
        try {
            consumo = Numeros.decimal(coluna(colunas, 2), Erro.NUMERO_INVALIDO);
        } catch (ErroDeAplicacao e) {
            problemas.add("Linha " + numero + " (" + nome + "): o consumo \"" + coluna(colunas, 2)
                    + "\" não é um número. Use vírgula para decimais, por exemplo 2,5, e escreva mil como 1000.");
            return;
        }
        itens.add(new ItemParaImportar(nome, unidade, coluna(colunas, 4), coluna(colunas, 3),
                consumo == null ? BigDecimal.ZERO : consumo));
    }

    private static String coluna(String[] colunas, int indice) {
        if (indice >= colunas.length) {
            return null;
        }
        String valor = colunas[indice].strip();
        return valor.isEmpty() ? null : valor;
    }

    private static String semAcento(String texto) {
        return Normalizer.normalize(texto.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
