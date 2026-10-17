package br.com.kvmsystem.orcamix.web.pagamento;

import br.com.kvmsystem.orcamix.application.port.Cobranca;
import br.com.kvmsystem.orcamix.web.config.PropriedadesOrcaMix;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;

@Configuration(proxyBeanMethods = false)
class PagamentoConfig {

    private static final Logger LOG = LoggerFactory.getLogger(PagamentoConfig.class);

    @Bean
    Cobranca cobranca(PropriedadesOrcaMix propriedades) {
        String token = propriedades.mercadopagoAccessToken();
        URI url = URI.create(propriedades.urlPublica());
        if (token == null || token.isBlank()) {
            LOG.warn("ORCAMIX_MERCADOPAGO_ACCESS_TOKEN vazio: checkout de assinatura usa CobrancaFalsa "
                    + "(só desenvolvimento/teste).");
            return new CobrancaFalsa(url);
        }
        return new MercadoPagoCobranca(token);
    }
}
