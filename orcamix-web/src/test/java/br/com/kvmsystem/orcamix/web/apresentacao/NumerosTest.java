package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NumerosTest {

    @ParameterizedTest(name = "{0}: \"{1}\" vira {2}")
    @CsvSource(delimiter = '|', textBlock = """
            # caso                 | digitado     | esperado
            inteiro                | 12           | 12
            vírgula decimal        | 5,50         | 5.50
            ponto decimal          | 5.5          | 5.5
            milhar com vírgula     | 1.234,56     | 1234.56
            mil com vírgula        | 1.000,00     | 1000
            mil sem ponto          | 1000         | 1000
            ponto com 2 decimais   | 12.50        | 12.50
            ponto com 4 decimais   | 1.2345       | 1.2345
            com R$ e espaços       | R$ 12,90     | 12.90
            espaço nas pontas      |   7,25       | 7.25
            zero                   | 0            | 0
            """)
    void leOQueAsPessoasDigitam(String caso, String digitado, String esperado) {
        assertThat(Numeros.decimal(digitado, Erro.DADOS_INVALIDOS)).isEqualByComparingTo(new BigDecimal(esperado));
    }

    @ParameterizedTest(name = "em branco: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "R$"})
    void campoEmBrancoVoltaNulo(String digitado) {
        assertThat(Numeros.decimal(digitado, Erro.DADOS_INVALIDOS)).isNull();
    }

    @ParameterizedTest(name = "inválido: \"{0}\"")
    @ValueSource(strings = {"abc", "1,2,3", "-5", "5 kg", "1e5", "99999999999999999999"})
    void textoQueNaoEUmNumeroViraOErroPedido(String digitado) {
        assertThatThrownBy(() -> Numeros.decimal(digitado, Erro.PRECO_INVALIDO))
                .isInstanceOfSatisfying(ErroDeAplicacao.class,
                        erro -> assertThat(erro.erro()).isEqualTo(Erro.PRECO_INVALIDO));
    }

    @ParameterizedTest(name = "ambíguo: \"{0}\"")
    @ValueSource(strings = {"1.000", "1.250", "R$ 2.160", "10.000.000", "0.500"})
    void pontoSeguidoDeTresDigitosSemVirgulaERecusadoEmVezDeAdivinhado(String digitado) {
        assertThatThrownBy(() -> Numeros.decimal(digitado, Erro.NUMERO_INVALIDO))
                .isInstanceOfSatisfying(ErroDeAplicacao.class,
                        erro -> assertThat(erro.erro()).isEqualTo(Erro.NUMERO_INVALIDO));
    }

    @Test
    void naoGuardaTextoGiganteNoDetalheDoErro() {
        assertThatThrownBy(() -> Numeros.decimal("x".repeat(500), Erro.DADOS_INVALIDOS))
                .isInstanceOfSatisfying(ErroDeAplicacao.class,
                        erro -> assertThat(erro.detalhe()).hasSizeLessThan(100));
    }
}
