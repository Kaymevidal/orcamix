package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.util.Objects;

/**
 * Algo encontrado sem saber de antemão de qual restaurante é — pelo token de
 * um link público — junto com o restaurante dono. Daí em diante, toda consulta
 * usa esse restaurante.
 */
public record NoEstabelecimento<T>(EstabelecimentoId estabelecimento, T valor) {

    public NoEstabelecimento {
        Objects.requireNonNull(estabelecimento, "estabelecimento é obrigatório");
        Objects.requireNonNull(valor, "valor é obrigatório");
    }
}
