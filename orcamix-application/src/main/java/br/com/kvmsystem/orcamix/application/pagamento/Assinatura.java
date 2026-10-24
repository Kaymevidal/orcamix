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
    private final Instant termosAceitosEm;
    private final String versaoDosTermos;

    /** Assinatura sem registro de aceite: as criadas antes de o aceite ser guardado. */
    public Assinatura(EstabelecimentoId estabelecimento, Plano plano, StatusDaAssinatura status,
                      BigDecimal valor, String idExterno, Instant criadoEm, Instant atualizadoEm) {
        this(estabelecimento, plano, status, valor, idExterno, criadoEm, atualizadoEm, null, null);
    }

    public Assinatura(EstabelecimentoId estabelecimento, Plano plano, StatusDaAssinatura status,
                      BigDecimal valor, String idExterno, Instant criadoEm, Instant atualizadoEm,
                      Instant termosAceitosEm, String versaoDosTermos) {
        if ((termosAceitosEm == null) != (versaoDosTermos == null)) {
            throw new IllegalArgumentException("data e versão do aceite andam juntas");
        }
        this.termosAceitosEm = termosAceitosEm;
        this.versaoDosTermos = versaoDosTermos;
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

    /** Assinatura nova, com o aceite dos termos e da política de privacidade feito agora. */
    public static Assinatura pendente(EstabelecimentoId estabelecimento, Plano plano, BigDecimal valor,
                                      String idExterno, Instant agora, String versaoDosTermos) {
        Objects.requireNonNull(versaoDosTermos, "versaoDosTermos");
        return new Assinatura(estabelecimento, plano, StatusDaAssinatura.PENDENTE, valor, idExterno, agora, agora,
                agora, versaoDosTermos);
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

    /** Quando o aceite foi feito; nulo nas assinaturas anteriores ao registro do aceite. */
    public Instant termosAceitosEm() {
        return termosAceitosEm;
    }

    /** A versão dos termos e da política aceita (a data do texto); nula como {@link #termosAceitosEm()}. */
    public String versaoDosTermos() {
        return versaoDosTermos;
    }
}
