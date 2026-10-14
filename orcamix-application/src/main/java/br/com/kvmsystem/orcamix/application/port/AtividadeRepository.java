package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.util.List;
import java.util.Set;

/**
 * A trilha de auditoria do restaurante. Só acrescenta: não há como alterar
 * nem apagar uma atividade.
 */
public interface AtividadeRepository {

    void add(EstabelecimentoId estabelecimento, Atividade atividade);

    /**
     * As mais recentes primeiro; na mesma hora, a gravada por último vem antes.
     *
     * @param tipos vazio = todos os tipos
     */
    List<Atividade> findRecentes(EstabelecimentoId estabelecimento, Set<TipoDeAtividade> tipos, int limite,
                                 int deslocamento);
}
