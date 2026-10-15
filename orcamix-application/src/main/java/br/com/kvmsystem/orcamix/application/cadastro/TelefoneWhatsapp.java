package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;

import java.util.regex.Pattern;

/**
 * Converte o telefone do jeito que o usuário digita — "(15) 99999-8888",
 * "15 99999 8888", "+55 15 99999-8888" — para o E.164 que o domínio exige.
 * Sem "+", número de 10 ou 11 dígitos é tratado como brasileiro.
 */
final class TelefoneWhatsapp {

    private TelefoneWhatsapp() {
    }

    private static final Pattern E164 = Pattern.compile("\\+[1-9]\\d{7,14}");

    static String normalizar(String digitado) {
        if (digitado == null || digitado.isBlank()) {
            throw invalido(digitado);
        }
        String texto = digitado.strip();
        String digitos = texto.replaceAll("\\D", "");
        String telefone;
        if (texto.startsWith("+")) {
            telefone = "+" + digitos;
        } else {
            digitos = digitos.replaceFirst("^0+", "");
            if (digitos.length() == 10 || digitos.length() == 11) {
                telefone = "+55" + digitos;
            } else if ((digitos.length() == 12 || digitos.length() == 13) && digitos.startsWith("55")) {
                telefone = "+" + digitos;
            } else {
                throw invalido(digitado);
            }
        }
        if (!E164.matcher(telefone).matches()) {
            throw invalido(digitado);
        }
        return telefone;
    }

    /** O detalhe vai para o log: diz o tamanho, nunca o número, que é dado pessoal. */
    private static ErroDeAplicacao invalido(String digitado) {
        String detalhe = digitado == null || digitado.isBlank()
                ? "em branco"
                : "digitado com " + digitado.replaceAll("\\D", "").length() + " dígitos";
        return new ErroDeAplicacao(Erro.TELEFONE_INVALIDO, detalhe);
    }
}
