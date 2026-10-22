package br.com.kvmsystem.orcamix.application.importacao;

import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;

import java.util.List;
import java.util.Optional;

/**
 * O que a importação fez.
 *
 * @param cadastrados          nomes dos itens novos
 * @param jaCadastrados        nomes que já estavam no cadastro e ficaram como estavam
 * @param quantidadesLancadas  quantos itens tiveram a quantidade lançada na contagem
 * @param contagem             a contagem que recebeu as quantidades; vazia se a planilha não trazia nenhuma
 * @param avisos               uma frase por quantidade que não foi lançada, dizendo o porquê
 */
public record PlanilhaImportada(List<String> cadastrados, List<String> jaCadastrados, int quantidadesLancadas,
                                Optional<ContagemId> contagem, List<String> avisos) {

    public PlanilhaImportada {
        cadastrados = List.copyOf(cadastrados);
        jaCadastrados = List.copyOf(jaCadastrados);
        avisos = List.copyOf(avisos);
    }
}
