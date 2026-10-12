package br.com.kvmsystem.orcamix.domain.funcionario;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FuncionarioTest {

    @Test
    void funcionarioNovoNasceAtivo() {
        Funcionario maria = Funcionario.novo("  Maria  ", "+5515988887777");

        assertThat(maria.nome()).isEqualTo("Maria");
        assertThat(maria.ativo()).isTrue();
    }

    @Test
    void desativarNaoApagaEPodeVoltar() {
        Funcionario maria = Funcionario.novo("Maria", "+5515988887777");

        maria.desativar();
        assertThat(maria.ativo()).isFalse();
        maria.reativar();
        assertThat(maria.ativo()).isTrue();
    }

    @ParameterizedTest(name = "rejeita \"{0}\"")
    @ValueSource(strings = {"15988887777", "(15) 98888-7777", "+55", ""})
    void telefonePrecisaEstarEmE164(String telefone) {
        assertThatThrownBy(() -> Funcionario.novo("Maria", telefone)).isInstanceOf(IllegalArgumentException.class);
    }
}
