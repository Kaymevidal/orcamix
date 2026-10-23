package br.com.kvmsystem.orcamix.application.pagamento;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.pagamento.AcessoDaConta.Situacao;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Quem pode usar o sistema, pela situação da assinatura. Cada linha da tabela é uma borda. */
class AcessoDaContaTest {

    private final Cenario c = new Cenario();
    private final AcessoDaConta acesso = new AcessoDaConta(c.banco.assinaturas, c.relogio);

    private void assinar(StatusDaAssinatura status) {
        c.banco.assinaturas.save(new Assinatura(c.restaurante, Plano.MENSAL, status, new BigDecimal("149.00"),
                "sub-1", c.relogio.instant(), c.relogio.instant()));
    }

    @Test
    void contaCriadaPorComandoNaoTemAssinaturaEFicaLiberada() {
        assertThat(acesso.situacao(c.restaurante)).isEqualTo(Situacao.LIBERADA);
    }

    @ParameterizedTest(name = "{0}, {1} horas depois do cadastro -> {2}")
    @CsvSource({
            "AUTORIZADA, 0,    LIBERADA",
            "AUTORIZADA, 4000, LIBERADA",
            "PENDENTE,   0,    LIBERADA",
            "PENDENTE,   47,   LIBERADA",
            "PENDENTE,   48,   PAGAMENTO_NAO_CONFIRMADO",
            "PENDENTE,   500,  PAGAMENTO_NAO_CONFIRMADO",
            "PAUSADA,    0,    ASSINATURA_PAUSADA",
            "PAUSADA,    4000, ASSINATURA_PAUSADA",
            "CANCELADA,  0,    ASSINATURA_CANCELADA",
            "CANCELADA,  4000, ASSINATURA_CANCELADA",
    })
    void situacaoPeloStatusEPeloTempo(StatusDaAssinatura status, long horas, Situacao esperada) {
        assinar(status);
        c.relogio.avancar(Duration.ofHours(horas));

        assertThat(acesso.situacao(c.restaurante)).isEqualTo(esperada);
    }

    @Test
    void autorizarDepoisDoPrazoDaCarenciaLiberaDeNovo() {
        assinar(StatusDaAssinatura.PENDENTE);
        c.relogio.avancar(Duration.ofDays(5));
        assertThat(acesso.situacao(c.restaurante)).isEqualTo(Situacao.PAGAMENTO_NAO_CONFIRMADO);

        Assinatura assinatura = c.banco.assinaturas.findByEstabelecimento(c.restaurante).orElseThrow();
        assinatura.atualizarStatus(StatusDaAssinatura.AUTORIZADA, c.relogio.instant());
        c.banco.assinaturas.save(assinatura);

        assertThat(acesso.situacao(c.restaurante)).isEqualTo(Situacao.LIBERADA);
    }

    @Test
    void assinaturaDeUmRestauranteNaoBloqueiaOutro() {
        assinar(StatusDaAssinatura.CANCELADA);

        assertThat(acesso.situacao(c.outroRestaurante())).isEqualTo(Situacao.LIBERADA);
    }

    @Test
    void quemEstaBloqueadoRecebeAMensagemDoCatalogoComCodigo() {
        assertThat(Situacao.LIBERADA.motivo()).isEmpty();
        assertThat(Situacao.PAGAMENTO_NAO_CONFIRMADO.motivo()).contains(Erro.PAGAMENTO_NAO_CONFIRMADO);
        assertThat(Situacao.ASSINATURA_PAUSADA.motivo().orElseThrow().codigo()).isEqualTo("PAG-05");
        assertThat(Situacao.ASSINATURA_CANCELADA.motivo().orElseThrow().codigo()).isEqualTo("PAG-06");
        for (Situacao s : Situacao.values()) {
            assertThat(s.liberada()).isEqualTo(s == Situacao.LIBERADA);
        }
    }
}
