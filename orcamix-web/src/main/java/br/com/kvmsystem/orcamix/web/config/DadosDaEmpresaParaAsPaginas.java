package br.com.kvmsystem.orcamix.web.config;

import br.com.kvmsystem.orcamix.application.pagamento.TextosLegais;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Põe em toda página os dados de quem vende e a data dos textos legais, para o rodapé, a política
 * de privacidade, os termos e o reembolso nunca divergirem entre si.
 */
@ControllerAdvice
class DadosDaEmpresaParaAsPaginas {

    private static final DateTimeFormatter POR_EXTENSO =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu", Locale.forLanguageTag("pt-BR"));

    private final PropriedadesOrcaMix.Empresa empresa;

    DadosDaEmpresaParaAsPaginas(PropriedadesOrcaMix propriedades) {
        this.empresa = propriedades.empresa();
    }

    @ModelAttribute("empresa")
    PropriedadesOrcaMix.Empresa empresa() {
        return empresa;
    }

    /** Ex.: {@code 24 de outubro de 2026}. */
    @ModelAttribute("dataDosTextos")
    String dataDosTextos() {
        return POR_EXTENSO.format(TextosLegais.DATA);
    }
}
