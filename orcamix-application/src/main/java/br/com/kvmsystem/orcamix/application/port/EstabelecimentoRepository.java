package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.util.Optional;

public interface EstabelecimentoRepository {

    Optional<Estabelecimento> findById(EstabelecimentoId id);

    void save(Estabelecimento estabelecimento);
}
