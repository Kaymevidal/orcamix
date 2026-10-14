package br.com.kvmsystem.orcamix.web.apresentacao;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Como números, dinheiro e datas aparecem nas telas, em português do Brasil.
 * Usado nos modelos como {@code ${@fmt.dinheiro(valor)}}.
 */
@Component("fmt")
public class Formatos {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR);
    private static final DateTimeFormatter DATA_E_HORA =
            DateTimeFormatter.ofPattern("EEE, dd/MM 'às' HH:mm", PT_BR);
    private static final DateTimeFormatter MOMENTO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", PT_BR);
    private static final DateTimeFormatter PARA_CAMPO_DE_DATA_E_HORA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    /** "R$ 1.234,56". */
    public String dinheiro(BigDecimal valor) {
        if (valor == null) {
            return "—";
        }
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return "R$ " + formato.format(valor);
    }

    /** Como {@link #dinheiro} com o sinal explícito: "+ R$ 2,00" e "− R$ 2,00". Zero fica "R$ 0,00". */
    public String diferenca(BigDecimal valor) {
        if (valor == null || valor.signum() == 0) {
            return dinheiro(BigDecimal.ZERO);
        }
        return (valor.signum() > 0 ? "+ " : "− ") + dinheiro(valor.abs());
    }

    /** Preço por unidade, que pode ter mais de dois decimais: "R$ 4,995". */
    public String precoUnitario(BigDecimal valor) {
        if (valor == null) {
            return "—";
        }
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(4);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return "R$ " + formato.format(valor);
    }

    /** "10", "2,5" — sem zeros sobrando. */
    public String quantidade(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(3);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato.format(valor);
    }

    /** O valor como entra num campo de texto: "2,5", sem separador de milhar. */
    public String campo(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    public String data(LocalDate data) {
        return data == null ? "" : DATA.format(data);
    }

    /** "ter, 13/10 às 18:00", na hora do restaurante. */
    public String dataEHora(Instant instante, ZoneId fuso) {
        return instante == null ? "" : DATA_E_HORA.format(instante.atZone(fuso));
    }

    /** "14/10/2026 10:43:07", na hora do restaurante: o horário exato, para a trilha de auditoria. */
    public String momento(Instant instante, ZoneId fuso) {
        return instante == null ? "" : MOMENTO.format(instante.atZone(fuso == null ? BRASILIA : fuso));
    }

    /** O valor de um {@code <input type="datetime-local">}, na hora do restaurante. */
    public String paraCampoDeDataEHora(Instant instante, ZoneId fuso) {
        return instante == null ? "" : PARA_CAMPO_DE_DATA_E_HORA.format(instante.atZone(fuso));
    }

    /** "+5515999998888" vira "(15) 99999-8888". O que não for número brasileiro fica como veio. */
    public String telefone(String e164) {
        if (e164 == null) {
            return "";
        }
        if (e164.startsWith("+55") && (e164.length() == 14 || e164.length() == 13)) {
            String ddd = e164.substring(3, 5);
            String numero = e164.substring(5);
            int corte = numero.length() - 4;
            return "(" + ddd + ") " + numero.substring(0, corte) + "-" + numero.substring(corte);
        }
        return e164;
    }
}
