package br.com.kvmsystem.orcamix.application.teste;

import java.util.ServiceLoader;

/**
 * De onde o {@link Cenario} tira o banco. Sem nada registrado, é o
 * {@link BancoEmMemoria}. O módulo de persistência registra a sua fábrica em
 * {@code META-INF/services} e roda estes mesmos testes sobre PostgreSQL.
 */
public interface FabricaDeBanco {

    /** Um banco vazio: cada teste começa do zero. */
    Banco novo();

    static Banco padrao() {
        return ServiceLoader.load(FabricaDeBanco.class).findFirst()
                .map(FabricaDeBanco::novo)
                .orElseGet(BancoEmMemoria::novo);
    }
}
