package br.com.kvmsystem.orcamix.application.pagamento;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.port.AssinaturaRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Diz se o restaurante pode usar o sistema, pela situação da assinatura.
 *
 * <ul>
 *   <li>sem assinatura (conta criada por comando de administração): liberada;</li>
 *   <li>autorizada: liberada (o teste grátis já vem dentro da autorização do Mercado Pago);</li>
 *   <li>pendente: liberada só na carência de {@link #CARENCIA_DO_CHECKOUT}, para a notificação do
 *       provedor chegar ou a pessoa terminar o pagamento; depois disso, bloqueada;</li>
 *   <li>pausada ou cancelada: bloqueada.</li>
 * </ul>
 *
 * <p>Bloquear é só impedir o uso das telas. Nada é apagado, e os links já enviados a
 * funcionários e fornecedores continuam valendo.
 */
public final class AcessoDaConta {

    public static final Duration CARENCIA_DO_CHECKOUT = Duration.ofDays(2);

    private final AssinaturaRepository assinaturas;
    private final Clock relogio;

    public AcessoDaConta(AssinaturaRepository assinaturas, Clock relogio) {
        this.assinaturas = Objects.requireNonNull(assinaturas, "assinaturas");
        this.relogio = Objects.requireNonNull(relogio, "relogio");
    }

    /** O que pode acontecer com quem entra: usar o sistema ou ver por que está bloqueado. */
    public enum Situacao {
        LIBERADA(null),
        PAGAMENTO_NAO_CONFIRMADO(Erro.PAGAMENTO_NAO_CONFIRMADO),
        ASSINATURA_PAUSADA(Erro.ASSINATURA_PAUSADA),
        ASSINATURA_CANCELADA(Erro.ASSINATURA_CANCELADA);

        private final Erro motivo;

        Situacao(Erro motivo) {
            this.motivo = motivo;
        }

        public boolean liberada() {
            return motivo == null;
        }

        /** A mensagem do catálogo para quem está bloqueado; vazio se está liberada. */
        public Optional<Erro> motivo() {
            return Optional.ofNullable(motivo);
        }
    }

    public Situacao situacao(EstabelecimentoId restaurante) {
        Optional<Assinatura> encontrada = assinaturas.findByEstabelecimento(restaurante);
        if (encontrada.isEmpty()) {
            return Situacao.LIBERADA;
        }
        Assinatura assinatura = encontrada.get();
        return switch (assinatura.status()) {
            case AUTORIZADA -> Situacao.LIBERADA;
            case PAUSADA -> Situacao.ASSINATURA_PAUSADA;
            case CANCELADA -> Situacao.ASSINATURA_CANCELADA;
            case PENDENTE -> relogio.instant().isBefore(assinatura.criadoEm().plus(CARENCIA_DO_CHECKOUT))
                    ? Situacao.LIBERADA
                    : Situacao.PAGAMENTO_NAO_CONFIRMADO;
        };
    }
}
