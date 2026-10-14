package br.com.kvmsystem.orcamix.application.auditoria;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Como o detalhe de uma atividade é escrito: em português, com números e
 * datas do Brasil, e só com o que o responsável precisa para entender o que
 * mudou. Telefone e e-mail são dado pessoal: a trilha diz que mudaram, nunca
 * para quê.
 */
public final class Detalhe {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR);
    private static final DateTimeFormatter DATA_E_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", PT_BR);

    private final List<String> mudancas = new ArrayList<>();

    private Detalhe() {
    }

    /** Para descrever uma alteração campo a campo. */
    public static Detalhe mudancas() {
        return new Detalhe();
    }

    /** Anota "campo: antes → depois" se o valor mudou. */
    public Detalhe campo(String nome, Object antes, Object depois) {
        if (!iguais(antes, depois)) {
            mudancas.add(nome + ": " + texto(antes) + " → " + texto(depois));
        }
        return this;
    }

    /**
     * Anota só que o campo mudou ("WhatsApp alterado"), sem os valores: para
     * telefone, e-mail e texto livre, onde alguém pode ter escrito um contato.
     * A trilha não se apaga, então o que for pessoal não pode entrar nela.
     */
    public Detalhe sigiloso(String aviso, Object antes, Object depois) {
        if (!iguais(antes, depois)) {
            mudancas.add(aviso);
        }
        return this;
    }

    public boolean nadaMudou() {
        return mudancas.isEmpty();
    }

    /** "Arroz — consumo semanal: 20 → 25; local: Despensa → Câmara fria". */
    public String de(String assunto) {
        return mudancas.isEmpty() ? assunto : assunto + " — " + String.join("; ", mudancas);
    }

    /** "13", "2,5" — sem zeros sobrando. */
    public static String quantidade(BigDecimal valor) {
        if (valor == null) {
            return "(vazio)";
        }
        BigDecimal limpo = valor.stripTrailingZeros();
        if (limpo.scale() < 0) {
            limpo = limpo.setScale(0);
        }
        return limpo.toPlainString().replace('.', ',');
    }

    /** "R$ 1.234,56". */
    public static String dinheiro(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return "R$ " + formato.format(valor == null ? BigDecimal.ZERO : valor);
    }

    /** "+ R$ 2,00", "− R$ 2,00", "R$ 0,00". */
    public static String diferenca(BigDecimal valor) {
        if (valor == null || valor.signum() == 0) {
            return dinheiro(BigDecimal.ZERO);
        }
        return (valor.signum() > 0 ? "+ " : "− ") + dinheiro(valor.abs());
    }

    public static String data(LocalDate data) {
        return DATA.format(data);
    }

    public static String dataEHora(Instant instante, ZoneId fuso) {
        return DATA_E_HORA.format(instante.atZone(fuso));
    }

    /** "1 item", "3 itens". */
    public static String contagem(long quantos, String singular, String plural) {
        return quantos + " " + (quantos == 1 ? singular : plural);
    }

    private static boolean iguais(Object antes, Object depois) {
        if (antes instanceof BigDecimal a && depois instanceof BigDecimal b) {
            return a.compareTo(b) == 0;
        }
        return Objects.equals(vazioComoNulo(antes), vazioComoNulo(depois));
    }

    private static Object vazioComoNulo(Object valor) {
        return valor instanceof String texto && texto.isBlank() ? null : valor;
    }

    private static String texto(Object valor) {
        Object normal = vazioComoNulo(valor);
        if (normal == null) {
            return "(vazio)";
        }
        return normal instanceof BigDecimal numero ? quantidade(numero) : normal.toString();
    }
}
