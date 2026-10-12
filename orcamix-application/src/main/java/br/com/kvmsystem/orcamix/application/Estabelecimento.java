package br.com.kvmsystem.orcamix.application;

import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.time.ZoneId;
import java.util.Objects;

/**
 * O restaurante que usa o sistema: o nome que aparece nas mensagens e nas
 * páginas por link, e o fuso em que "hoje" e o prazo são calculados.
 */
public record Estabelecimento(String nome, ZoneId fuso) {

    public Estabelecimento {
        nome = Validacoes.exigirTexto(nome, "nome");
        Objects.requireNonNull(fuso, "fuso é obrigatório");
    }
}
