package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.application.pagamento.Assinatura;
import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.util.Optional;

public interface AssinaturaRepository {

    void save(Assinatura assinatura);

    Optional<Assinatura> findByEstabelecimento(EstabelecimentoId estabelecimento);

    Optional<Assinatura> findByIdExterno(String idExterno);

    long contarComStatus(StatusDaAssinatura status);
}
