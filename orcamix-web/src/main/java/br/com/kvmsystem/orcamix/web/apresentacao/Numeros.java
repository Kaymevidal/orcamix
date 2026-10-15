package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** Lê o que as pessoas digitam: "5,50", "1.234,56", "5.5", "R$ 12". */
public final class Numeros {

    private static final Pattern NUMERO = Pattern.compile("\\d{1,12}(\\.\\d{1,6})?");

    /**
     * "1.000" sem vírgula tanto pode ser mil quanto um: adivinhar errado faz
     * comprar mil vezes mais, ou o fornecedor errado ganhar a cotação.
     */
    private static final Pattern AMBIGUO = Pattern.compile("\\d{1,3}(\\.\\d{3})+");

    private Numeros() {
    }

    /**
     * @return o número, ou nulo se o campo está em branco
     * @throws ErroDeAplicacao com {@code erroSeInvalido} se não é um número
     */
    public static BigDecimal decimal(String digitado, Erro erroSeInvalido) {
        if (digitado == null) {
            return null;
        }
        String texto = digitado.strip().replace("R$", "").replace(" ", "").replace(" ", "");
        if (texto.isEmpty()) {
            return null;
        }
        if (AMBIGUO.matcher(texto).matches()) {
            throw new ErroDeAplicacao(erroSeInvalido, "número ambíguo: " + abreviar(digitado));
        }
        // com vírgula, a vírgula é o decimal e o ponto separa milhar: "1.234,56"
        if (texto.contains(",")) {
            texto = texto.replace(".", "").replace(',', '.');
        }
        if (!NUMERO.matcher(texto).matches()) {
            throw new ErroDeAplicacao(erroSeInvalido, "valor digitado: " + abreviar(digitado));
        }
        return new BigDecimal(texto);
    }

    private static String abreviar(String texto) {
        return texto.length() <= 30 ? texto : texto.substring(0, 30) + "…";
    }
}
