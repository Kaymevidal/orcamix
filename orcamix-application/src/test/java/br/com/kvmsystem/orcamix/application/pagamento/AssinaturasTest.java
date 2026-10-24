package br.com.kvmsystem.orcamix.application.pagamento;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.port.Cobranca;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

class AssinaturasTest {

    private static final String VERSAO = TextosLegais.VERSAO;

    private final Cenario c = new Cenario();
    private CobrancaFalsa cobranca;
    private Assinaturas assinaturas;

    @BeforeEach
    void montar() {
        cobranca = new CobrancaFalsa();
        assinaturas = new Assinaturas(c.contas, c.banco.assinaturas, cobranca, c.banco.transacao, c.relogio,
                URI.create("https://orcamix.teste"));
    }

    @Test
    void resumoMostraMensalEAnualComEquivalente() {
        ResumoDePrecos resumo = assinaturas.resumo();
        assertThat(resumo.mensal()).isEqualByComparingTo("149.00");
        assertThat(resumo.anual()).isEqualByComparingTo("1490.00");
        assertThat(resumo.mensalEquivalenteAnual()).isEqualByComparingTo("124.17");
        assertThat(resumo.diasDeTeste()).isEqualTo(30);
    }

    @Test
    void iniciarCriaContaAssinaturaPendenteEDevolveUrl() {
        CheckoutIniciado checkout = assinaturas.iniciar("Bistrô Ana", "Ana", "ana@bistro.com", "senha-boa-1",
                Plano.MENSAL, VERSAO);

        assertThat(checkout.valor()).isEqualByComparingTo("149.00");
        assertThat(checkout.urlDoCheckout()).isEqualTo(URI.create("https://mp.teste/checkout/sub-1"));
        assertThat(c.banco.usuarios.findByEmail("ana@bistro.com")).isPresent();
        Assinatura salva = c.banco.assinaturas.findByEstabelecimento(checkout.estabelecimento()).orElseThrow();
        assertThat(salva.status()).isEqualTo(StatusDaAssinatura.PENDENTE);
        assertThat(salva.idExterno()).isEqualTo("sub-1");
    }

    @Test
    void oAceiteDosTermosFicaGravadoComADataEAVersaoDoTexto() {
        CheckoutIniciado checkout = assinaturas.iniciar("Bistrô Ana", "Ana", "ana@bistro.com", "senha-boa-1",
                Plano.MENSAL, "2026-10-24");

        Assinatura salva = c.banco.assinaturas.findByEstabelecimento(checkout.estabelecimento()).orElseThrow();
        assertThat(salva.versaoDosTermos()).isEqualTo("2026-10-24");
        assertThat(salva.termosAceitosEm()).isEqualTo(c.relogio.instant());
    }

    @Test
    void oAceiteSobreviveAAtualizacaoDoStatusPeloWebhook() {
        CheckoutIniciado checkout = assinaturas.iniciar("Bistrô", "Ana", "ana@bistro.com", "senha-boa-1",
                Plano.MENSAL, "2026-10-24");
        c.relogio.avancar(java.time.Duration.ofDays(1));
        cobranca.status.put("sub-1", StatusDaAssinatura.AUTORIZADA);

        assinaturas.processarNotificacao("sub-1");

        Assinatura salva = c.banco.assinaturas.findByEstabelecimento(checkout.estabelecimento()).orElseThrow();
        assertThat(salva.status()).isEqualTo(StatusDaAssinatura.AUTORIZADA);
        assertThat(salva.versaoDosTermos()).isEqualTo("2026-10-24");
        assertThat(salva.termosAceitosEm()).isBefore(salva.atualizadoEm());
    }

    @Test
    void assinaturaAntigaSemAceiteContinuaValida() {
        Assinatura antiga = new Assinatura(c.restaurante, Plano.MENSAL, StatusDaAssinatura.AUTORIZADA,
                new java.math.BigDecimal("149.00"), "sub-antiga", c.relogio.instant(), c.relogio.instant());
        c.banco.assinaturas.save(antiga);

        Assinatura lida = c.banco.assinaturas.findByEstabelecimento(c.restaurante).orElseThrow();
        assertThat(lida.termosAceitosEm()).isNull();
        assertThat(lida.versaoDosTermos()).isNull();
    }

    @Test
    void anualCustaDezMeses() {
        CheckoutIniciado checkout = assinaturas.iniciar("Rede", "Ana", "ana@rede.com", "senha-boa-1", Plano.ANUAL, VERSAO);
        assertThat(checkout.valor()).isEqualByComparingTo("1490.00");
    }

    @Test
    void emailEmUsoFalhaAntesDoCheckout() {
        falhaCom(Erro.EMAIL_EM_USO, () -> assinaturas.iniciar("Outro", "Ana", "joao@restaurante.com.br",
                "senha-boa-1", Plano.MENSAL, VERSAO));
        assertThat(cobranca.pedidos).isEmpty();
    }

    @Test
    void planoNuloFalha() {
        falhaCom(Erro.PLANO_INVALIDO, () -> assinaturas.iniciar("Bistrô", "Ana", "ana@bistro.com", "senha-boa-1",
                null, VERSAO));
    }

    @Test
    void cobrancaForaDoArViraErroClaro() {
        cobranca.falhar = true;
        falhaCom(Erro.COBRANCA_INDISPONIVEL, () -> assinaturas.iniciar("Bistrô", "Ana", "ana@bistro.com",
                "senha-boa-1", Plano.MENSAL, VERSAO));
    }

    @Test
    void webhookAtualizaStatus() {
        CheckoutIniciado checkout = assinaturas.iniciar("Bistrô", "Ana", "ana@bistro.com", "senha-boa-1",
                Plano.MENSAL, VERSAO);
        cobranca.status.put("sub-1", StatusDaAssinatura.AUTORIZADA);
        assinaturas.processarNotificacao("sub-1");

        assertThat(c.banco.assinaturas.findByEstabelecimento(checkout.estabelecimento()).orElseThrow().status())
                .isEqualTo(StatusDaAssinatura.AUTORIZADA);
    }

    private static final class CobrancaFalsa implements Cobranca {
        private final AtomicInteger sequencia = new AtomicInteger();
        final Map<String, StatusDaAssinatura> status = new HashMap<>();
        final Map<String, PedidoDeCheckout> pedidos = new HashMap<>();
        boolean falhar;

        @Override
        public Checkout criarCheckout(PedidoDeCheckout pedido) {
            if (falhar) {
                throw new IllegalStateException("mercado pago fora");
            }
            String id = "sub-" + sequencia.incrementAndGet();
            pedidos.put(id, pedido);
            status.put(id, StatusDaAssinatura.PENDENTE);
            return new Checkout(id, URI.create("https://mp.teste/checkout/" + id));
        }

        @Override
        public StatusExterno consultar(String idExterno) {
            StatusDaAssinatura s = status.getOrDefault(idExterno, StatusDaAssinatura.PENDENTE);
            return new StatusExterno(idExterno, s);
        }
    }
}