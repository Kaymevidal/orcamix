package br.com.kvmsystem.orcamix.application.port;

import java.util.function.Supplier;

/**
 * Executa um bloco numa transação do banco: ou grava tudo, ou nada. Os casos de
 * uso não sabem que existe Spring; quem implementa isto é a persistência.
 */
public interface TransactionRunner {

    <T> T inTransaction(Supplier<T> work);

    default void runInTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }
}
