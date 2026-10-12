package br.com.kvmsystem.orcamix.application.teste;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public final class Verificacoes {

    private Verificacoes() {
    }

    /** A operação falha com o erro de usuário esperado — nunca com exceção crua. */
    public static void falhaCom(Erro esperado, ThrowingCallable operacao) {
        assertThatThrownBy(operacao).isInstanceOfSatisfying(ErroDeAplicacao.class,
                erro -> assertThat(erro.erro()).isEqualTo(esperado));
    }
}
