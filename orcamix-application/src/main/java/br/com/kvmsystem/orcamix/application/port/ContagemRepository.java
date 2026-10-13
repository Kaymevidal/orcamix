package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;

import java.util.Optional;

public interface ContagemRepository {

    Optional<Contagem> findById(EstabelecimentoId estabelecimento, ContagemId id);

    /** A contagem com status ABERTA, se houver. Só existe uma por vez. */
    Optional<Contagem> findAberta(EstabelecimentoId estabelecimento);

    /** A contagem que tem uma lista de funcionário com este token, e de qual restaurante ela é. */
    Optional<NoEstabelecimento<Contagem>> findByTokenDeLista(String token);

    void save(EstabelecimentoId estabelecimento, Contagem contagem);
}
