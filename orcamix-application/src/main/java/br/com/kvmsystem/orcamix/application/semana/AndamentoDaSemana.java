package br.com.kvmsystem.orcamix.application.semana;

import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.util.Optional;

/**
 * Em que passo da semana o restaurante está — é o que a tela inicial mostra:
 * qual é a próxima coisa a fazer. Só lê; não muda nada.
 */
public final class AndamentoDaSemana {

    public enum Etapa {
        /** Nunca contou nada. Próximo passo: abrir uma contagem. */
        SEM_RODADA,
        /** Contagem aberta: lançar quantidades, mandar listas, revisar. */
        CONTANDO,
        /** Contagem fechada e ainda sem cotação. Próximo passo: gerar a cotação. */
        PRONTA_PARA_COTAR,
        /** Cotação montada, enviada ou recebendo respostas: comparar e escolher. */
        COTANDO,
        /** Cotação virou pedidos: conferir e enviar ao fornecedor. */
        PEDIDOS
    }

    /**
     * @param contagem a contagem desta etapa, ou nulo em {@link Etapa#SEM_RODADA}
     * @param cotacao  a cotação desta etapa, ou nulo antes de ela existir
     */
    public record Situacao(Etapa etapa, ContagemId contagem, CotacaoId cotacao) {

        public Optional<ContagemId> contagemOpcional() {
            return Optional.ofNullable(contagem);
        }

        public Optional<CotacaoId> cotacaoOpcional() {
            return Optional.ofNullable(cotacao);
        }
    }

    private final ContagemRepository contagens;
    private final CotacaoRepository cotacoes;

    public AndamentoDaSemana(ContagemRepository contagens, CotacaoRepository cotacoes) {
        this.contagens = contagens;
        this.cotacoes = cotacoes;
    }

    public Situacao situacao(EstabelecimentoId estabelecimento) {
        Optional<Cotacao> cotacao = cotacoes.findMaisRecente(estabelecimento);
        // só existe uma cotação em andamento por vez, e ela é sempre a mais recente
        if (cotacao.isPresent() && cotacao.get().status().emAndamento()) {
            return new Situacao(Etapa.COTANDO, cotacao.get().contagem(), cotacao.get().id());
        }
        Optional<Contagem> contagem = contagens.findMaisRecente(estabelecimento);
        if (contagem.isEmpty()) {
            return new Situacao(Etapa.SEM_RODADA, null, null);
        }
        Contagem recente = contagem.get();
        if (recente.aberta()) {
            return new Situacao(Etapa.CONTANDO, recente.id(), null);
        }
        // cotação cancelada não gerou pedido: a contagem volta a estar pronta para cotar
        if (cotacao.isPresent() && cotacao.get().status() == StatusCotacao.FECHADA
                && cotacao.get().contagem().equals(recente.id())) {
            return new Situacao(Etapa.PEDIDOS, recente.id(), cotacao.get().id());
        }
        return new Situacao(Etapa.PRONTA_PARA_COTAR, recente.id(), null);
    }
}
