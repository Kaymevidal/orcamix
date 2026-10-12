package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;

import java.util.Optional;

public interface CotacaoRepository {

    Optional<Cotacao> findById(CotacaoId id);

    /** A cotação que ainda não foi fechada, se houver. Só existe uma por vez. */
    Optional<Cotacao> findEmAndamento();

    /** A cotação que tem um fornecedor com este token. */
    Optional<Cotacao> findByToken(String token);

    void save(Cotacao cotacao);
}
