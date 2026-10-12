package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;

import java.util.Optional;

public interface ContagemRepository {

    Optional<Contagem> findById(ContagemId id);

    /** A contagem com status ABERTA, se houver. Só existe uma por vez. */
    Optional<Contagem> findAberta();

    /** A contagem que tem uma lista de funcionário com este token. */
    Optional<Contagem> findByTokenDeLista(String token);

    void save(Contagem contagem);
}
