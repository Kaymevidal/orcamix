package br.com.kvmsystem.orcamix.application.conta;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

/** A conta do João é criada no {@link Cenario}: joao@restaurante.com.br / senha-do-joao. */
class ContasTest {

    private final Cenario c = new Cenario();

    @Test
    void contaCriadaTemORestauranteEAsenhaSoComoHash() {
        Estabelecimento restaurante = c.banco.estabelecimentos.findById(c.restaurante).orElseThrow();
        Usuario joao = c.banco.usuarios.findByEmail("joao@restaurante.com.br").orElseThrow();

        assertThat(restaurante.nome()).isEqualTo("Restaurante do João");
        assertThat(restaurante.fuso()).isEqualTo(Cenario.FUSO);
        assertThat(joao.estabelecimento()).isEqualTo(c.restaurante);
        assertThat(joao.senhaHash()).isNotEqualTo("senha-do-joao").doesNotContain("senha-do-joao");
    }

    @Test
    void entraComEmailESenhaEDevolveORestaurante() {
        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao")).hasValueSatisfying(logado -> {
            assertThat(logado.estabelecimento()).isEqualTo(c.restaurante);
            assertThat(logado.nome()).isEqualTo("João");
        });
    }

    @Test
    void emailNoLoginIgnoraMaiusculasEEspacos() {
        assertThat(c.autenticacao.entrar("  Joao@Restaurante.COM.BR ", "senha-do-joao")).isPresent();
    }

    @Test
    void senhaErradaNaoEntra() {
        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "senha-errada")).isEmpty();
        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "SENHA-DO-JOAO")).isEmpty();
        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", null)).isEmpty();
    }

    @Test
    void emailInexistenteConfereASenhaMesmoAssimParaNaoEntregarQueNaoExiste() {
        int antes = c.codificador.conferencias;

        assertThat(c.autenticacao.entrar("ninguem@restaurante.com.br", "qualquer-senha")).isEmpty();

        assertThat(c.codificador.conferencias).isEqualTo(antes + 1);
    }

    @Test
    void usuarioDesativadoNaoEntra() {
        Usuario joao = c.banco.usuarios.findByEmail("joao@restaurante.com.br").orElseThrow();
        joao.desativar();
        c.banco.usuarios.save(joao);

        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao")).isEmpty();
    }

    @Test
    void emailEUnicoNoSistemaInteiro() {
        falhaCom(Erro.EMAIL_EM_USO, () -> c.contas.criarConta("Outro restaurante", Cenario.FUSO, "Outro",
                "JOAO@restaurante.com.br", "outra-senha-boa"));
    }

    @ParameterizedTest(name = "e-mail \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"joao", "joao@restaurante", "joao @restaurante.com"})
    void emailInvalido(String email) {
        falhaCom(Erro.EMAIL_INVALIDO, () -> c.contas.criarConta("Bistrô", Cenario.FUSO, "Ana", email, "senha-boa-1"));
    }

    @ParameterizedTest(name = "senha \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"1234567", "curta"})
    void senhaComMenosDeOitoCaracteres(String senha) {
        falhaCom(Erro.SENHA_FRACA, () -> c.contas.criarConta("Bistrô", Cenario.FUSO, "Ana", "ana@bistro.com", senha));
    }

    @Test
    void nomeDoRestauranteObrigatorio() {
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.contas.criarConta("  ", Cenario.FUSO, "Ana", "ana@bistro.com", "senha-boa-1"));
    }

    @Test
    void senhaEsquecidaNosRedefinimos() {
        c.contas.redefinirSenha("joao@restaurante.com.br", "senha-nova-do-joao");

        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao")).isEmpty();
        assertThat(c.autenticacao.entrar("joao@restaurante.com.br", "senha-nova-do-joao")).isPresent();
        falhaCom(Erro.USUARIO_NAO_ENCONTRADO, () -> c.contas.redefinirSenha("ninguem@x.com", "senha-boa-1"));
        falhaCom(Erro.SENHA_FRACA, () -> c.contas.redefinirSenha("joao@restaurante.com.br", "curta"));
    }

    @Test
    void sessaoAbertaCaiQuandoASenhaETrocada() {
        UsuarioLogado logado = c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao").orElseThrow();
        assertThat(c.autenticacao.continuaValida(logado)).isTrue();

        c.contas.redefinirSenha("joao@restaurante.com.br", "senha-nova-do-joao");

        assertThat(c.autenticacao.continuaValida(logado)).isFalse();
        UsuarioLogado deNovo = c.autenticacao.entrar("joao@restaurante.com.br", "senha-nova-do-joao").orElseThrow();
        assertThat(c.autenticacao.continuaValida(deNovo)).isTrue();
    }

    @Test
    void sessaoAbertaCaiQuandoOUsuarioEDesativado() {
        UsuarioLogado logado = c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao").orElseThrow();
        Usuario joao = c.banco.usuarios.findByEmail("joao@restaurante.com.br").orElseThrow();
        joao.desativar();
        c.banco.usuarios.save(joao);

        assertThat(c.autenticacao.continuaValida(logado)).isFalse();
    }

    @Test
    void sessaoComRestauranteTrocadoOuCarimboInventadoNaoVale() {
        UsuarioLogado logado = c.autenticacao.entrar("joao@restaurante.com.br", "senha-do-joao").orElseThrow();
        EstabelecimentoId outro = c.outroRestaurante();

        assertThat(c.autenticacao.continuaValida(new UsuarioLogado(logado.usuario(), outro, "João",
                logado.carimbo()))).isFalse();
        assertThat(c.autenticacao.continuaValida(new UsuarioLogado(logado.usuario(), c.restaurante, "João",
                "0".repeat(32)))).isFalse();
        assertThat(logado.carimbo()).doesNotContain("senha-do-joao");
    }

    @Test
    void cadaContaEUmRestauranteDiferente() {
        EstabelecimentoId ana = c.outroRestaurante();

        assertThat(ana).isNotEqualTo(c.restaurante);
        assertThat(c.autenticacao.entrar("ana@bistro.com.br", "senha-da-ana"))
                .hasValueSatisfying(logada -> assertThat(logada.estabelecimento()).isEqualTo(ana));
    }
}
