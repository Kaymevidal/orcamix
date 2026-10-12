package br.com.kvmsystem.orcamix.application.contagem;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.necessidade.Necessidade;
import br.com.kvmsystem.orcamix.domain.necessidade.ResultadoNecessidade;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

class ContagemDeEstoqueTest {

    private final Cenario c = new Cenario().comCatalogo();

    @Test
    void abreComADataDeHojeNoFusoDoRestaurante() {
        ContagemId id = c.contagem.abrir("João");

        Contagem aberta = c.contagem.contagemAberta().orElseThrow();
        assertThat(aberta.id()).isEqualTo(id);
        assertThat(aberta.data()).isEqualTo(LocalDate.of(2026, 10, 11));
    }

    @Test
    void soUmaContagemAbertaPorVez() {
        c.contagem.abrir("João");

        falhaCom(Erro.CONTAGEM_JA_ABERTA, () -> c.contagem.abrir("Maria"));
    }

    @Test
    void quantidadeNegativaOuVaziaERecusada() {
        ContagemId id = c.contagem.abrir("João");

        falhaCom(Erro.QUANTIDADE_INVALIDA, () -> c.contagem.registrar(id, c.arroz, dec("-1")));
        falhaCom(Erro.QUANTIDADE_INVALIDA, () -> c.contagem.registrar(id, c.arroz, null));
    }

    @Test
    void itemDesativadoOuInexistenteERecusado() {
        ContagemId id = c.contagem.abrir("João");
        c.cadastroDeItens.desativar(c.sal);

        falhaCom(Erro.ITEM_INATIVO, () -> c.contagem.registrar(id, c.sal, dec("1")));
        falhaCom(Erro.ITEM_NAO_ENCONTRADO, () -> c.contagem.registrar(id, ItemId.novo(), dec("1")));
    }

    @Test
    void contagemFechadaNaoAceitaLancamento() {
        ContagemId id = c.contagem.abrir("João");
        c.contagem.fechar(id);

        falhaCom(Erro.CONTAGEM_FECHADA, () -> c.contagem.registrar(id, c.arroz, dec("1")));
        falhaCom(Erro.CONTAGEM_FECHADA, () -> c.contagem.fechar(id));
        falhaCom(Erro.CONTAGEM_NAO_ENCONTRADA, () -> c.contagem.fechar(ContagemId.novo()));
    }

    @Test
    void mostraANecessidadeAntesDeFechar() {
        ContagemId id = c.contagem.abrir("João");
        c.contagem.registrar(id, c.arroz, dec("13"));
        c.contagem.registrar(id, c.feijao, dec("4"));
        c.contagem.desfazer(id, c.feijao);

        ResultadoNecessidade necessidade = c.contagem.necessidade(id);

        assertThat(necessidade.aComprar()).extracting(n -> n.item().id()).containsExactly(c.arroz);
        assertThat(necessidade.aComprar()).extracting(Necessidade::quantidade)
                .allSatisfy(q -> assertThat(q).isEqualByComparingTo("7"));
        assertThat(necessidade.quantidadeSemContagem()).isEqualTo(4);
    }
}
