package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;

import java.util.Optional;

public interface CotacaoRepository {

    Optional<Cotacao> findById(EstabelecimentoId estabelecimento, CotacaoId id);

    /** A cotação que ainda não foi fechada, se houver. Só existe uma por vez. */
    Optional<Cotacao> findEmAndamento(EstabelecimentoId estabelecimento);

    /** A cotação que tem um fornecedor com este token, e de qual restaurante ela é. */
    Optional<NoEstabelecimento<Cotacao>> findByToken(String token);

    void save(EstabelecimentoId estabelecimento, Cotacao cotacao);
}
