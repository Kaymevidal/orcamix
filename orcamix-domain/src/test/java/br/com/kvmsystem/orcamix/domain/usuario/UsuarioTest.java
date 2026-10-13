package br.com.kvmsystem.orcamix.domain.usuario;

import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UsuarioTest {

    private final EstabelecimentoId restaurante = EstabelecimentoId.novo();

    @ParameterizedTest(name = "\"{0}\" vira \"{1}\"")
    @CsvSource({
            "joao@restaurante.com.br, joao@restaurante.com.br",
            "'  Joao@Restaurante.COM.br ', joao@restaurante.com.br",
            "JOAO.SILVA+compras@gmail.com, joao.silva+compras@gmail.com",
    })
    void emailFicaEmMinusculasESemEspacos(String digitado, String guardado) {
        assertThat(Usuario.novo(restaurante, "João", digitado, "hash").email()).isEqualTo(guardado);
    }

    @ParameterizedTest(name = "rejeita \"{0}\"")
    @ValueSource(strings = {"joao", "joao@", "@restaurante.com", "joao@restaurante", "jo ao@restaurante.com", " "})
    void emailInvalido(String email) {
        assertThatThrownBy(() -> Usuario.novo(restaurante, "João", email, "hash"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toStringNaoMostraOHash() {
        Usuario usuario = Usuario.novo(restaurante, "João", "joao@restaurante.com.br", "hash-secreto");

        assertThat(usuario.toString()).doesNotContain("hash-secreto");
    }

    @Test
    void trocarSenhaEDesativar() {
        Usuario usuario = Usuario.novo(restaurante, "João", "joao@restaurante.com.br", "hash-1");

        usuario.trocarSenha("hash-2");
        usuario.desativar();

        assertThat(usuario.senhaHash()).isEqualTo("hash-2");
        assertThat(usuario.ativo()).isFalse();
    }

    @Test
    void hojeNoFusoDoRestaurante() {
        Estabelecimento saoPaulo = Estabelecimento.novo("Restaurante do João", ZoneId.of("America/Sao_Paulo"));
        Instant domingo22hEmSaoPaulo = Instant.parse("2026-10-12T01:00:00Z");

        assertThat(saoPaulo.hoje(domingo22hEmSaoPaulo)).isEqualTo(LocalDate.of(2026, 10, 11));
    }
}
