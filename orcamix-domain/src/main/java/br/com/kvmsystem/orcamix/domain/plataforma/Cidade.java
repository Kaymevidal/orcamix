package br.com.kvmsystem.orcamix.domain.plataforma;

import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;

/**
 * Cidade e UF, como o usuário digita.
 *
 * <p>A comparação ignora acento e caixa, porque "Itapetininga" e "ITAPETININGA"
 * são a mesma cidade e o restaurante não deveria sumir da área de entrega de um
 * fornecedor por causa de um til. O texto original é preservado para exibição.
 */
public record Cidade(String nome, String uf) {

    public Cidade {
        nome = Validacoes.exigirTexto(nome, "nome da cidade");
        uf = Validacoes.exigirTexto(uf, "uf").toUpperCase(Locale.ROOT);
        if (uf.length() != 2) {
            throw new IllegalArgumentException("uf deve ter 2 letras");
        }
    }

    public static Cidade de(String nome, String uf) {
        return new Cidade(nome, uf);
    }

    /** Forma canônica para comparar e indexar: sem acento, minúscula, com a UF. */
    public String chave() {
        return semAcento(nome).toLowerCase(Locale.ROOT).trim() + "/" + uf;
    }

    public boolean mesmaQue(Cidade outra) {
        return outra != null && chave().equals(outra.chave());
    }

    private static String semAcento(String valor) {
        return Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    }

    @Override
    public boolean equals(Object outro) {
        return outro instanceof Cidade c && chave().equals(c.chave());
    }

    @Override
    public int hashCode() {
        return Objects.hash(chave());
    }

    @Override
    public String toString() {
        return nome + "/" + uf;
    }
}
