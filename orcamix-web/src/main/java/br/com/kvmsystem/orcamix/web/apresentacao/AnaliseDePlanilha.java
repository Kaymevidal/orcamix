package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.importacao.ImportacaoDePlanilha;
import br.com.kvmsystem.orcamix.application.importacao.LinhaDaPlanilha;
import br.com.kvmsystem.orcamix.domain.item.Unidade;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Entende a planilha do restaurante sem exigir um modelo: acha o cabeçalho,
 * reconhece as colunas pelo nome ("Produto", "Qtd", "Und."…), deduz a unidade
 * pelo nome do produto quando não há coluna de unidade e diz, linha por linha,
 * o que vai acontecer. Nada é cadastrado aqui: o usuário confere a prévia e
 * confirma.
 *
 * <p>Sem cabeçalho reconhecível, lê na mesma ordem de "Colar da planilha":
 * nome, unidade, consumo por semana, onde fica e categoria.
 */
public final class AnaliseDePlanilha {

    public static final int MAXIMO_DE_LINHAS = 500;

    public enum Campo {
        NOME("nome do produto"), UNIDADE("unidade"), QUANTIDADE("quantidade contada"),
        CONSUMO("consumo por semana"), LOCAL("onde fica"), CATEGORIA("categoria");

        private final String descricao;

        Campo(String descricao) {
            this.descricao = descricao;
        }

        public String descricao() {
            return descricao;
        }
    }

    public enum Situacao { NOVO, JA_CADASTRADO, COM_PROBLEMA }

    /**
     * @param numero      a linha na planilha, contando o cabeçalho, como o Excel mostra
     * @param observacao  o que o usuário precisa saber da linha, ou nulo
     */
    public record Linha(int numero, String nome, Unidade unidade, BigDecimal consumo, BigDecimal quantidade,
                        String local, String categoria, Situacao situacao, String observacao,
                        boolean unidadeDiverge) {

        public boolean importavel() {
            return situacao != Situacao.COM_PROBLEMA;
        }
    }

    /** @param campo vazio quando a coluna não é usada (preço, código…) */
    public record Coluna(String cabecalho, Optional<Campo> campo) {
    }

    public record Resultado(List<Coluna> colunas, boolean semCabecalho, List<Linha> linhas,
                            List<String> problemasGerais) {

        public Resultado {
            colunas = List.copyOf(colunas);
            linhas = List.copyOf(linhas);
            problemasGerais = List.copyOf(problemasGerais);
        }

        public long novos() {
            return linhas.stream().filter(l -> l.situacao() == Situacao.NOVO).count();
        }

        public long jaCadastrados() {
            return linhas.stream().filter(l -> l.situacao() == Situacao.JA_CADASTRADO).count();
        }

        public long comProblema() {
            return linhas.stream().filter(l -> l.situacao() == Situacao.COM_PROBLEMA).count();
        }

        /** Linhas cuja quantidade vai ser lançada (a de unidade diferente do cadastro não entra). */
        public long comQuantidade() {
            return linhas.stream().filter(l -> l.importavel() && l.quantidade() != null && !l.unidadeDiverge())
                    .count();
        }

        public boolean podeImportar() {
            return problemasGerais.isEmpty() && linhas.stream().anyMatch(Linha::importavel);
        }

        /** As linhas que entram, num texto que volta no formulário de confirmação. */
        public String dadosParaConfirmar() {
            StringBuilder dados = new StringBuilder();
            for (Linha linha : linhas) {
                if (!linha.importavel()) {
                    continue;
                }
                dados.append(String.join("\t", limpo(linha.nome()),
                                linha.unidade() == null ? "" : linha.unidade().name(),
                                linha.consumo() == null ? "" : linha.consumo().toPlainString(),
                                linha.quantidade() == null ? "" : linha.quantidade().toPlainString(),
                                limpo(linha.local()), limpo(linha.categoria())))
                        .append('\n');
            }
            return dados.toString();
        }
    }

    private static final Map<Campo, List<String>> SINONIMOS = new EnumMap<>(Map.of(
            Campo.CONSUMO, List.of("consumo", "semanal", "por semana", "media", "gasto semanal", "uso semanal"),
            Campo.QUANTIDADE, List.of("quantidade", "qtd", "qtde", "quant", "estoque", "contagem", "contado",
                    "contada", "saldo", "em estoque"),
            Campo.UNIDADE, List.of("unidade", "un", "und", "unid", "medida", "um", "u m"),
            Campo.NOME, List.of("nome", "produto", "produtos", "item", "itens", "descricao", "mercadoria",
                    "insumo", "materia prima"),
            Campo.LOCAL, List.of("local", "onde fica", "localizacao", "setor", "deposito", "armazenamento",
                    "prateleira"),
            Campo.CATEGORIA, List.of("categoria", "grupo", "tipo", "familia", "secao", "classe")));

    /** Ordem de teste: "quantidade consumida por semana" é consumo, não estoque. */
    private static final List<Campo> ORDEM = List.of(Campo.CONSUMO, Campo.QUANTIDADE, Campo.UNIDADE, Campo.NOME,
            Campo.LOCAL, Campo.CATEGORIA);

    /** Coluna que fala de limite ou de dinheiro nunca é a quantidade contada. */
    private static final List<String> IGNORAR = List.of("minimo", "maximo", "ideal", "preco", "valor", "custo",
            "total", "codigo", "cod", "sku", "ean");

    private static final Map<String, Unidade> UNIDADES = new HashMap<>();

    static {
        for (String s : List.of("kg", "kgs", "k", "quilo", "quilos", "kilo", "kilos", "quilograma", "quilogramas")) {
            UNIDADES.put(s, Unidade.KG);
        }
        for (String s : List.of("un", "und", "unid", "unidade", "unidades", "u", "pc", "pcs", "peca", "pecas",
                "pct", "pcte", "pacote", "pacotes", "lata", "latas", "garrafa", "garrafas", "frasco", "frascos",
                "saco", "sacos", "bandeja", "bandejas", "pote", "potes", "vidro", "vidros", "sache", "saches")) {
            UNIDADES.put(s, Unidade.UN);
        }
        for (String s : List.of("cx", "cxs", "caixa", "caixas", "fardo", "fardos", "engradado", "engradados")) {
            UNIDADES.put(s, Unidade.CX);
        }
        for (String s : List.of("l", "lt", "lts", "litro", "litros")) {
            UNIDADES.put(s, Unidade.L);
        }
        for (String s : List.of("maco", "macos", "mc")) {
            UNIDADES.put(s, Unidade.MACO);
        }
    }

    private static final List<String> UNIDADES_FORA = List.of("g", "gr", "grama", "gramas", "ml", "mililitro",
            "mililitros", "dz", "duzia", "duzias");

    /** "Tomate (cx)", "Tomate [cx]", "Tomate - cx" ou "Tomate cx": a unidade separada do nome, nunca grudada num número. */
    private static final Pattern UNIDADE_NO_NOME = Pattern.compile(
            "^(.*?\\S)\\s*(?:\\(([^()]+)\\)|\\[([^\\[\\]]+)]|-\\s*(\\S+)|\\s(\\S+))\\s*$");

    private AnaliseDePlanilha() {
    }

    /**
     * @param cadastrados unidade de cada item já cadastrado, pela chave de nome da importação
     */
    public static Resultado analisar(List<List<String>> celulas, Map<String, Unidade> cadastrados) {
        List<String> problemasGerais = new ArrayList<>();
        int cabecalho = acharCabecalho(celulas);
        Map<Campo, Integer> posicao = new EnumMap<>(Campo.class);
        List<Coluna> colunas = new ArrayList<>();
        boolean semCabecalho = cabecalho < 0;
        if (semCabecalho) {
            List<Campo> ordem = List.of(Campo.NOME, Campo.UNIDADE, Campo.CONSUMO, Campo.LOCAL, Campo.CATEGORIA);
            for (int i = 0; i < ordem.size(); i++) {
                posicao.put(ordem.get(i), i);
            }
        } else {
            List<String> titulos = celulas.get(cabecalho);
            for (int i = 0; i < titulos.size(); i++) {
                String titulo = titulos.get(i).strip();
                if (titulo.isEmpty()) {
                    continue;
                }
                Optional<Campo> campo = reconhecer(titulo).filter(c -> !posicao.containsKey(c));
                if (campo.isPresent()) {
                    posicao.put(campo.get(), i);
                }
                colunas.add(new Coluna(titulo, campo));
            }
        }

        List<Linha> linhas = new ArrayList<>();
        Map<String, Integer> vistos = new HashMap<>();
        int preenchidas = 0;
        for (int i = cabecalho + 1; i < celulas.size(); i++) {
            List<String> linha = celulas.get(i);
            if (linha.stream().allMatch(String::isBlank)) {
                continue;
            }
            if (++preenchidas > MAXIMO_DE_LINHAS) {
                problemasGerais.add("A planilha passa de " + MAXIMO_DE_LINHAS
                        + " produtos. Divida em partes e envie uma de cada vez.");
                break;
            }
            linhas.add(analisarLinha(i + 1, linha, posicao, cadastrados, vistos));
        }
        if (linhas.isEmpty() && problemasGerais.isEmpty()) {
            problemasGerais.add("Nenhum produto encontrado na primeira aba da planilha.");
        }
        return new Resultado(colunas, semCabecalho, linhas, problemasGerais);
    }

    private static Linha analisarLinha(int numero, List<String> linha, Map<Campo, Integer> posicao,
                                       Map<String, Unidade> cadastrados, Map<String, Integer> vistos) {
        String nome = celula(linha, posicao.get(Campo.NOME));
        String local = celula(linha, posicao.get(Campo.LOCAL));
        String categoria = celula(linha, posicao.get(Campo.CATEGORIA));
        if (nome == null) {
            return problema(numero, null, local, categoria, "Falta o nome do produto.");
        }

        List<String> observacoes = new ArrayList<>();
        String unidadeDigitada = celula(linha, posicao.get(Campo.UNIDADE));
        Unidade unidade = null;
        if (unidadeDigitada != null) {
            unidade = UNIDADES.get(normalizar(unidadeDigitada).replace(" ", ""));
            if (unidade == null) {
                String fora = normalizar(unidadeDigitada).replace(" ", "");
                return problema(numero, nome, local, categoria, UNIDADES_FORA.contains(fora)
                        ? "A unidade \"" + unidadeDigitada + "\" não existe no OrçaFood. Converta para kg, L ou un "
                        + "(500 g = 0,5 kg)."
                        : "A unidade \"" + unidadeDigitada + "\" não foi entendida. Use kg, un, cx, L ou maço.");
            }
        } else {
            Optional<NomeEUnidade> doNome = unidadeNoNome(nome);
            if (doNome.isPresent()) {
                nome = doNome.get().nome();
                unidade = doNome.get().unidade();
                observacoes.add("Unidade deduzida do nome: " + unidade.sigla() + ".");
            }
        }

        BigDecimal consumo;
        BigDecimal quantidade;
        try {
            consumo = Numeros.decimal(celula(linha, posicao.get(Campo.CONSUMO)), Erro.NUMERO_INVALIDO);
        } catch (ErroDeAplicacao e) {
            return problema(numero, nome, local, categoria, "O consumo \"" + celula(linha, posicao.get(Campo.CONSUMO))
                    + "\" não é um número. Use vírgula para decimais e escreva mil como 1000.");
        }
        try {
            quantidade = Numeros.decimal(celula(linha, posicao.get(Campo.QUANTIDADE)), Erro.NUMERO_INVALIDO);
        } catch (ErroDeAplicacao e) {
            return problema(numero, nome, local, categoria, "A quantidade \""
                    + celula(linha, posicao.get(Campo.QUANTIDADE))
                    + "\" não é um número. Use vírgula para decimais e escreva mil como 1000.");
        }

        String chave = ImportacaoDePlanilha.chaveDoNome(nome);
        Integer primeira = vistos.putIfAbsent(chave, numero);
        if (primeira != null) {
            return problema(numero, nome, local, categoria, "Repetido: o mesmo produto já está na linha " + primeira + ".");
        }

        Unidade doCadastro = cadastrados.get(chave);
        if (doCadastro != null) {
            boolean diverge = unidade != null && unidade != doCadastro && quantidade != null;
            if (diverge) {
                observacoes.add("Na planilha está em " + unidade.sigla() + " e no cadastro em " + doCadastro.sigla()
                        + ": a quantidade não vai ser lançada.");
            } else if (quantidade == null) {
                observacoes.add("Já cadastrado e sem quantidade: fica como está.");
            }
            return new Linha(numero, nome, unidade, consumo, quantidade, local, categoria, Situacao.JA_CADASTRADO,
                    juntar(observacoes), diverge);
        }
        if (unidade == null) {
            return problema(numero, nome, local, categoria,
                    "Falta a unidade. Crie uma coluna \"Unidade\" com kg, un, cx, L ou maço.");
        }
        if (consumo == null) {
            observacoes.add("Sem consumo por semana: preencha no cadastro para o item entrar nas compras.");
        }
        return new Linha(numero, nome, unidade, consumo, quantidade, local, categoria, Situacao.NOVO,
                juntar(observacoes), false);
    }

    /** Lê de volta o que {@link Resultado#dadosParaConfirmar()} escreveu — e confere de novo, porque veio do navegador. */
    public static List<LinhaDaPlanilha> lerConfirmacao(String dados) {
        List<LinhaDaPlanilha> linhas = new ArrayList<>();
        if (dados == null) {
            throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, "confirmação sem dados");
        }
        for (String texto : dados.split("\\R")) {
            if (texto.isBlank()) {
                continue;
            }
            String[] campos = texto.split("\t", -1);
            if (campos.length != 6 || campos[0].isBlank() || linhas.size() >= MAXIMO_DE_LINHAS) {
                throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, "linha de confirmação inválida");
            }
            try {
                linhas.add(new LinhaDaPlanilha(campos[0].strip(),
                        campos[1].isBlank() ? null : Unidade.valueOf(campos[1]),
                        vazioENulo(campos[5]), vazioENulo(campos[4]),
                        numero(campos[2]), numero(campos[3])));
            } catch (IllegalArgumentException e) {
                throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, "linha de confirmação inválida");
            }
        }
        if (linhas.isEmpty()) {
            throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, "confirmação sem linhas");
        }
        return linhas;
    }

    private static BigDecimal numero(String texto) {
        if (texto.isBlank()) {
            return null;
        }
        BigDecimal numero = new BigDecimal(texto.strip());
        if (numero.signum() < 0) {
            throw new IllegalArgumentException("negativo");
        }
        return numero;
    }

    private static int acharCabecalho(List<List<String>> celulas) {
        for (int i = 0; i < Math.min(celulas.size(), 10); i++) {
            List<Campo> reconhecidos = celulas.get(i).stream().map(AnaliseDePlanilha::reconhecer)
                    .flatMap(Optional::stream).distinct().toList();
            if (reconhecidos.contains(Campo.NOME) && reconhecidos.size() >= 2) {
                return i;
            }
        }
        return -1;
    }

    static Optional<Campo> reconhecer(String titulo) {
        String normal = normalizar(titulo);
        if (normal.isEmpty()) {
            return Optional.empty();
        }
        String comEspacos = " " + normal + " ";
        if (IGNORAR.stream().anyMatch(p -> comEspacos.contains(" " + p + " "))) {
            return Optional.empty();
        }
        for (Campo campo : ORDEM) {
            for (String sinonimo : SINONIMOS.get(campo)) {
                if (normal.equals(sinonimo) || comEspacos.contains(" " + sinonimo + " ")) {
                    return Optional.of(campo);
                }
            }
        }
        return Optional.empty();
    }

    private record NomeEUnidade(String nome, Unidade unidade) {
    }

    private static Optional<NomeEUnidade> unidadeNoNome(String nome) {
        Matcher m = UNIDADE_NO_NOME.matcher(nome.strip());
        if (!m.matches()) {
            return Optional.empty();
        }
        String candidata = m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3)
                : m.group(4) != null ? m.group(4) : m.group(5);
        Unidade unidade = UNIDADES.get(normalizar(candidata).replace(" ", ""));
        if (unidade == null) {
            return Optional.empty();
        }
        // "Tomate cx" continua com o nome que o restaurante usa; parênteses e traço saem
        String nomeLimpo = m.group(5) != null ? nome.strip() : m.group(1).strip();
        return Optional.of(new NomeEUnidade(nomeLimpo, unidade));
    }

    private static Linha problema(int numero, String nome, String local, String categoria, String motivo) {
        return new Linha(numero, nome, null, null, null, local, categoria, Situacao.COM_PROBLEMA, motivo, false);
    }

    private static String celula(List<String> linha, Integer indice) {
        if (indice == null || indice >= linha.size()) {
            return null;
        }
        String valor = linha.get(indice).strip();
        return valor.isEmpty() ? null : valor;
    }

    private static String juntar(List<String> observacoes) {
        return observacoes.isEmpty() ? null : String.join(" ", observacoes);
    }

    private static String vazioENulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private static String limpo(String texto) {
        return texto == null ? "" : texto.replaceAll("[\\t\\r\\n]+", " ").strip();
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip();
    }
}
