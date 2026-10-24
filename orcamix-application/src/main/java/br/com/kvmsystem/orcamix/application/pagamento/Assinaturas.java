package br.com.kvmsystem.orcamix.application.pagamento;

import br.com.kvmsystem.orcamix.application.conta.AdministracaoDeContas;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.AssinaturaRepository;
import br.com.kvmsystem.orcamix.application.port.Cobranca;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Cadastro público com cobrança: cria a conta, abre o checkout no meio de
 * pagamento e atualiza o status quando chega a notificação.
 */
public final class Assinaturas {

    private final AdministracaoDeContas contas;
    private final AssinaturaRepository assinaturas;
    private final Cobranca cobranca;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final URI urlPublica;

    public Assinaturas(AdministracaoDeContas contas, AssinaturaRepository assinaturas, Cobranca cobranca,
                       TransactionRunner transacao, Clock relogio, URI urlPublica) {
        this.contas = Objects.requireNonNull(contas, "contas");
        this.assinaturas = Objects.requireNonNull(assinaturas, "assinaturas");
        this.cobranca = Objects.requireNonNull(cobranca, "cobranca");
        this.transacao = Objects.requireNonNull(transacao, "transacao");
        this.relogio = Objects.requireNonNull(relogio, "relogio");
        this.urlPublica = Objects.requireNonNull(urlPublica, "urlPublica");
    }

    public ResumoDePrecos resumo() {
        return new ResumoDePrecos(
                Precos.MENSAL,
                Precos.anual(),
                Precos.mensalEquivalenteDoAnual(),
                Precos.DIAS_DE_TESTE);
    }

    /**
     * Cria a conta do restaurante, grava a assinatura pendente e devolve a URL
     * do checkout. O HTTP do provedor fica fora da transação do banco.
     *
     * @param versaoDosTermos a versão dos textos legais que a pessoa aceitou ({@link TextosLegais#VERSAO});
     *                        fica gravada com a data do aceite
     */
    public CheckoutIniciado iniciar(String nomeDoRestaurante, String nomeDoUsuario, String email, String senha,
                                    Plano plano, String versaoDosTermos) {
        if (plano == null) {
            throw new ErroDeAplicacao(Erro.PLANO_INVALIDO, null);
        }
        Objects.requireNonNull(versaoDosTermos, "versaoDosTermos");
        BigDecimal valor = Precos.valorDo(plano);

        EstabelecimentoId restaurante = contas.criarConta(
                nomeDoRestaurante, ZoneId.of("America/Sao_Paulo"), nomeDoUsuario, email, senha);

        Cobranca.Checkout checkout;
        try {
            checkout = cobranca.criarCheckout(new Cobranca.PedidoDeCheckout(
                    restaurante, email, plano, valor, urlPublica.resolve("/assinar/obrigado")));
        } catch (RuntimeException e) {
            throw new ErroDeAplicacao(Erro.COBRANCA_INDISPONIVEL, e.getMessage(), e);
        }

        transacao.runInTransaction(() -> assinaturas.save(
                Assinatura.pendente(restaurante, plano, valor, checkout.idExterno(), relogio.instant(),
                        versaoDosTermos)));

        return new CheckoutIniciado(restaurante, plano, valor, checkout.url());
    }

    /** Atualiza o status a partir do id externo enviado na notificação do provedor. */
    public void processarNotificacao(String idExterno) {
        if (idExterno == null || idExterno.isBlank()) {
            return;
        }
        Cobranca.StatusExterno externo;
        try {
            externo = cobranca.consultar(idExterno);
        } catch (RuntimeException e) {
            throw new ErroDeAplicacao(Erro.COBRANCA_INDISPONIVEL, e.getMessage(), e);
        }
        if (externo == null || externo.status() == null) {
            return;
        }
        transacao.runInTransaction(() -> {
            Assinatura assinatura = assinaturas.findByIdExterno(externo.idExterno())
                    .orElseThrow(() -> new ErroDeAplicacao(Erro.ASSINATURA_NAO_ENCONTRADA, null));
            assinatura.atualizarStatus(externo.status(), relogio.instant());
            assinaturas.save(assinatura);
        });
    }
}
