package br.com.kvmsystem.orcamix.application.cadastro;

import java.util.List;

/**
 * O que a importação fez.
 *
 * @param cadastrados nomes dos itens criados
 * @param repetidos   nomes que já existiam no cadastro (ativos ou desativados) ou
 *                    vieram duas vezes na planilha: ficaram como estavam
 */
public record ItensImportados(List<String> cadastrados, List<String> repetidos) {

    public ItensImportados {
        cadastrados = List.copyOf(cadastrados);
        repetidos = List.copyOf(repetidos);
    }
}
