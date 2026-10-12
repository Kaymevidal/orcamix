package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.contagem.Contagem;
import br.com.kvmsystem.compras.domain.contagem.ContagemId;

import java.util.Optional;

public interface ContagemRepository {

    Optional<Contagem> findById(ContagemId id);

    /** A contagem com status ABERTA, se houver. Só existe uma por vez. */
    Optional<Contagem> findAberta();

    void save(Contagem contagem);
}
