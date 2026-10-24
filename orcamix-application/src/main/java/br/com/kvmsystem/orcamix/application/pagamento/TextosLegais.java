package br.com.kvmsystem.orcamix.application.pagamento;

import java.time.LocalDate;

/**
 * A versão dos termos de uso, da política de privacidade e da política de reembolso que
 * está no ar. É a data da última mudança de qualquer um dos três textos: o cadastro grava
 * essa data junto com o aceite, para provar qual texto a pessoa aceitou.
 *
 * <p>Mudou um dos três textos? Mude {@link #DATA} junto.
 */
public final class TextosLegais {

    public static final LocalDate DATA = LocalDate.of(2026, 10, 24);

    /** Como a versão é gravada no banco (a data em ISO, por exemplo {@code 2026-10-24}). */
    public static final String VERSAO = DATA.toString();

    private TextosLegais() {
    }
}
