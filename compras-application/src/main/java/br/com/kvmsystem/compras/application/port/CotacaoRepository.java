package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.cotacao.Cotacao;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;

import java.util.Optional;

public interface CotacaoRepository {

    Optional<Cotacao> findById(CotacaoId id);

    /** A cotação que ainda não foi fechada, se houver. Só existe uma por vez. */
    Optional<Cotacao> findEmAndamento();

    void save(Cotacao cotacao);
}
