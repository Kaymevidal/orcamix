package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;

import java.util.Optional;

public interface ContagemRepository {

    Optional<Contagem> findById(EstabelecimentoId estabelecimento, ContagemId id);

    /** A contagem com status ABERTA, se houver. Só existe uma por vez. */
    Optional<Contagem> findAberta(EstabelecimentoId estabelecimento);

    /**
     * A contagem mais recente, aberta ou fechada. Só para leitura (a tela inicial
     * decide em que etapa da semana o restaurante está): não trava a linha.
     */
    Optional<Contagem> findMaisRecente(EstabelecimentoId estabelecimento);

    /** A contagem que tem uma lista de funcionário com este token, e de qual restaurante ela é. */
    Optional<NoEstabelecimento<Contagem>> findByTokenDeLista(String token);

    void save(EstabelecimentoId estabelecimento, Contagem contagem);
}
