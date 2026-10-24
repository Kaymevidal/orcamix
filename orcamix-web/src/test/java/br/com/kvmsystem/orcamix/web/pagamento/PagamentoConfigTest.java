package br.com.kvmsystem.orcamix.web.pagamento;

import br.com.kvmsystem.orcamix.application.port.Cobranca;
import br.com.kvmsystem.orcamix.web.config.PropriedadesOrcaMix;
import br.com.kvmsystem.orcamix.web.config.PropriedadesOrcaMix.Captcha;
import br.com.kvmsystem.orcamix.web.config.PropriedadesOrcaMix.Empresa;
import br.com.kvmsystem.orcamix.web.config.PropriedadesOrcaMix.Limites;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** O cadastro público nunca pode abrir com a cobrança falsa: seria conta grátis para qualquer pessoa. */
class PagamentoConfigTest {

    private static final Empresa EMPRESA_COMPLETA =
            new Empresa("Empresa Ltda", "00.000.000/0001-00", "Rua A, 1", "", "contato@empresa.com.br");
    private static final Empresa SEM_CNPJ = new Empresa("", "", "", "", "contato@empresa.com.br");

    private static PropriedadesOrcaMix propriedades(String token, String modoDoCaptcha, Empresa empresa) {
        return new PropriedadesOrcaMix("https://orcafood.teste", token,
                new Captcha(modoDoCaptcha, "chave", "segredo"),
                new Limites(Duration.ofMinutes(15), 30, 5, 120, 30), empresa);
    }

    private final PagamentoConfig config = new PagamentoConfig();

    @Test
    void semCnpjENemTokenSobeComCobrancaFalsaEOCadastroFicaFechado() {
        Cobranca cobranca = config.cobranca(propriedades("", "turnstile", SEM_CNPJ));

        assertThat(cobranca).isInstanceOf(CobrancaFalsa.class);
        assertThat(SEM_CNPJ.completa()).isFalse();
    }

    @Test
    void comEmpresaCompletaEEmProducaoSemTokenAAplicacaoNaoSobe() {
        assertThatThrownBy(() -> config.cobranca(propriedades("", "turnstile", EMPRESA_COMPLETA)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ORCAMIX_MERCADOPAGO_ACCESS_TOKEN");
    }

    @Test
    void comEmpresaCompletaETokenUsaOMercadoPago() {
        Cobranca cobranca = config.cobranca(propriedades("APP_USR-token", "turnstile", EMPRESA_COMPLETA));

        assertThat(cobranca).isInstanceOf(MercadoPagoCobranca.class);
    }

    @Test
    void emDesenvolvimentoComCaptchaDesligadoACobrancaFalsaContinuaPermitida() {
        Cobranca cobranca = config.cobranca(propriedades("", "desligado", EMPRESA_COMPLETA));

        assertThat(cobranca).isInstanceOf(CobrancaFalsa.class);
    }

    @Test
    void aEmpresaIncompletaNaoAbreOCadastro() {
        assertThat(new Empresa("Empresa Ltda", "", "Rua A, 1", "", "x@y.com").completa()).isFalse();
        assertThat(new Empresa("Empresa Ltda", "00.000.000/0001-00", " ", "", "x@y.com").completa()).isFalse();
        assertThat(new Empresa("", "00.000.000/0001-00", "Rua A, 1", "", "x@y.com").completa()).isFalse();
        assertThat(EMPRESA_COMPLETA.completa()).isTrue();
    }
}
