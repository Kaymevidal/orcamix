package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.item.Item;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Uma lista de funcionário como o responsável vê na revisão.
 *
 * @param linkWhatsapp para reenviar o link ao funcionário
 */
public record ListaParaRevisar(ListaDeContagemId lista, String nomeFuncionario, StatusListaDeContagem status,
                               Optional<Instant> recebidaEm, List<Linha> itens, URI linkWhatsapp) {

    public ListaParaRevisar {
        itens = List.copyOf(itens);
    }

    /** @param quantidadeInformada nula se o funcionário não informou (ou ainda não enviou) */
    public record Linha(Item item, BigDecimal quantidadeInformada) {
    }
}
