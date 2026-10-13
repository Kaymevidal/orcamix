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
        ContagemId id = c.contagem.abrir(c.restaurante, "João");

        Contagem aberta = c.contagem.contagemAberta(c.restaurante).orElseThrow();
        assertThat(aberta.id()).isEqualTo(id);
        assertThat(aberta.data()).isEqualTo(LocalDate.of(2026, 10, 11));
    }

    @Test
    void soUmaContagemAbertaPorVez() {
        c.contagem.abrir(c.restaurante, "João");

        falhaCom(Erro.CONTAGEM_JA_ABERTA, () -> c.contagem.abrir(c.restaurante, "Maria"));
    }

    @Test
    void quantidadeNegativaOuVaziaERecusada() {
        ContagemId id = c.contagem.abrir(c.restaurante, "João");

        falhaCom(Erro.QUANTIDADE_INVALIDA, () -> c.contagem.registrar(c.restaurante, id, c.arroz, dec("-1")));
        falhaCom(Erro.QUANTIDADE_INVALIDA, () -> c.contagem.registrar(c.restaurante, id, c.arroz, null));
    }

    @Test
    void itemDesativadoOuInexistenteERecusado() {
        ContagemId id = c.contagem.abrir(c.restaurante, "João");
        c.cadastroDeItens.desativar(c.restaurante, c.sal);

        falhaCom(Erro.ITEM_INATIVO, () -> c.contagem.registrar(c.restaurante, id, c.sal, dec("1")));
        falhaCom(Erro.ITEM_NAO_ENCONTRADO, () -> c.contagem.registrar(c.restaurante, id, ItemId.novo(), dec("1")));
    }

    @Test
    void contagemFechadaNaoAceitaLancamento() {
        ContagemId id = c.contagem.abrir(c.restaurante, "João");
        c.contagem.fechar(c.restaurante, id);

        falhaCom(Erro.CONTAGEM_FECHADA, () -> c.contagem.registrar(c.restaurante, id, c.arroz, dec("1")));
        falhaCom(Erro.CONTAGEM_FECHADA, () -> c.contagem.fechar(c.restaurante, id));
        falhaCom(Erro.CONTAGEM_NAO_ENCONTRADA, () -> c.contagem.fechar(c.restaurante, ContagemId.novo()));
    }

    @Test
    void mostraANecessidadeAntesDeFechar() {
        ContagemId id = c.contagem.abrir(c.restaurante, "João");
        c.contagem.registrar(c.restaurante, id, c.arroz, dec("13"));
        c.contagem.registrar(c.restaurante, id, c.feijao, dec("4"));
        c.contagem.desfazer(c.restaurante, id, c.feijao);

        ResultadoNecessidade necessidade = c.contagem.necessidade(c.restaurante, id);

        assertThat(necessidade.aComprar()).extracting(n -> n.item().id()).containsExactly(c.arroz);
        assertThat(necessidade.aComprar()).extracting(Necessidade::quantidade)
                .allSatisfy(q -> assertThat(q).isEqualByComparingTo("7"));
        assertThat(necessidade.quantidadeSemContagem()).isEqualTo(4);
    }
}
