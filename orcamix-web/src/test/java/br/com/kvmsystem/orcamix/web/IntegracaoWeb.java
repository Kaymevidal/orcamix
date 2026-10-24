package br.com.kvmsystem.orcamix.web;

import br.com.kvmsystem.orcamix.application.conta.AdministracaoDeContas;
import br.com.kvmsystem.orcamix.application.conta.UsuarioLogado;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.persistence.PersistenciaJdbc;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.text.Normalizer;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A aplicação inteira de pé — Spring, segurança, telas, casos de uso e
 * PostgreSQL de verdade —, usada por MockMvc. O captcha fica desligado (o
 * login com captcha é testado à parte) e o limite de login por IP é folgado,
 * porque o MockMvc manda tudo do mesmo IP.
 */
@SpringBootTest(properties = {
        "orcamix.captcha.modo=desligado",
        "orcamix.url-publica=https://orcamix.teste",
        "orcamix.limites.login-por-ip=10000",
        "server.servlet.session.cookie.secure=false",
        "orcamix.empresa.razao-social=Empresa de Teste Ltda",
        "orcamix.empresa.cnpj=00.000.000/0001-00",
        "orcamix.empresa.endereco=Rua de Teste, 1, São Paulo/SP",
        "orcamix.empresa.encarregado=Fulana de Tal"
})
@AutoConfigureMockMvc
abstract class IntegracaoWeb {

    @Autowired
    protected MockMvc web;

    @Autowired
    protected AdministracaoDeContas contas;

    @Autowired
    protected PersistenciaJdbc persistencia;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", BancoDeTeste::url);
        registro.add("spring.datasource.username", () -> "postgres");
        registro.add("spring.datasource.password", () -> "");
    }

    /** Cria um restaurante com a conta de um usuário e devolve quem está logado nele. */
    protected UsuarioDaSessao novaConta(String restaurante, String nome) {
        String semAcentos = Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String email = semAcentos.toLowerCase().replace(' ', '.') + "." + UUID.randomUUID() + "@teste.com.br";
        EstabelecimentoId id = contas.criarConta(restaurante, ZoneId.of("America/Sao_Paulo"), nome, email,
                "senha-de-teste-123");
        return UsuarioDaSessao.de(UsuarioLogado.de(persistencia.usuarios().findByEmail(email).orElseThrow()));
    }

    /**
     * Chama um caso de uso direto, fora de uma requisição, com este usuário logado — como a
     * tela faria. Sem isso a ação falha: toda mudança do restaurante tem autor na trilha.
     */
    protected static <T> T emNomeDe(UsuarioDaSessao usuario, Supplier<T> acao) {
        SecurityContext anterior = SecurityContextHolder.getContext();
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(usuario, null,
                List.of(new SimpleGrantedAuthority("ROLE_RESTAURANTE"))));
        SecurityContextHolder.setContext(contexto);
        try {
            return acao.get();
        } finally {
            SecurityContextHolder.setContext(anterior);
        }
    }

    /** A requisição sai como se este usuário já tivesse entrado. */
    protected static RequestPostProcessor como(UsuarioDaSessao usuario) {
        return SecurityMockMvcRequestPostProcessors.authentication(UsernamePasswordAuthenticationToken
                .authenticated(usuario, null, List.of(new SimpleGrantedAuthority("ROLE_RESTAURANTE"))));
    }

    protected static RequestPostProcessor csrf() {
        return SecurityMockMvcRequestPostProcessors.csrf();
    }
}
