package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import org.springframework.transaction.support.TransactionOperations;

import java.util.function.Supplier;

/**
 * Executa o bloco numa transação do banco: se ele lança exceção, nada do que
 * gravou fica. Chamado dentro de outra transação, entra nela.
 */
public final class TransactionRunnerSpring implements TransactionRunner {

    private final TransactionOperations transacao;

    public TransactionRunnerSpring(TransactionOperations transacao) {
        this.transacao = transacao;
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return transacao.execute(status -> work.get());
    }
}
