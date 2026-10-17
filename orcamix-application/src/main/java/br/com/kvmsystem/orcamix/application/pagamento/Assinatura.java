package br.com.kvmsystem.orcamix.application.pagamento;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Assinatura do restaurante que entrou pelo cadastro público. Conta criada por
 * comando de administração não tem assinatura e permanece liberada.
 */
public final class Assinatura {

    private final EstabelecimentoId estabelecimento;
    private final Plano plano;
    private StatusDaAssinatura status;
    private final BigDecimal valor;
    private final String idExterno;
    private final Instant criadoEm;
    private Instant atualizadoEm;

    public Assinatura(EstabelecimentoId estabelecimento, Plano plano, StatusDaAssinatura status,
                      BigDecimal valor, String idExterno, Instant criadoEm, Instant atualizadoEm) {
        this.estabelecimento = Objects.requireNonNull(estabelecimento, "estabelecimento");
        this.plano = Objects.requireNonNull(plano, "plano");
        this.status = Objects.requireNonNull(status, "status");
        this.valor = Objects.requireNonNull(valor, "valor");
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("valor precisa ser positivo");
        }
        this.idExterno = Objects.requireNonNull(idExterno, "idExterno");
        if (idExterno.isBlank()) {
            throw new IllegalArgumentException("idExterno é obrigatório");
        }
        this.criadoEm = Objects.requireNonNull(criadoEm, "criadoEm");
        this.atualizadoEm = Objects.requireNonNull(atualizadoEm, "atualizadoEm");
    }

    public static Assinatura pendente(EstabelecimentoId estabelecimento, Plano plano, BigDecimal valor,
                                      String idExterno, Instant agora) {
        return new Assinatura(estabelecimento, plano, StatusDaAssinatura.PENDENTE, valor, idExterno, agora, agora);
    }

    public void atualizarStatus(StatusDaAssinatura novo, Instant agora) {
        this.status = Objects.requireNonNull(novo, "status");
        this.atualizadoEm = Objects.requireNonNull(agora, "agora");
    }

    public EstabelecimentoId estabelecimento() {
        return estabelecimento;
    }

    public Plano plano() {
        return plano;
    }

    public StatusDaAssinatura status() {
        return status;
    }

    public BigDecimal valor() {
        return valor;
    }

    public String idExterno() {
        return idExterno;
    }

    public Instant criadoEm() {
        return criadoEm;
    }

    public Instant atualizadoEm() {
        return atualizadoEm;
    }
}
