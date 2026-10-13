package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.RespostaItem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dois funcionários enviam a contagem, ou dois fornecedores respondem, no mesmo
 * instante: cada um lê a contagem (ou a cotação) inteira, muda a sua parte e
 * grava tudo. Sem trava, o segundo gravaria a versão velha por cima do que o
 * primeiro acabou de enviar. Aqui a primeira transação segura a leitura por
 * meio segundo, e a segunda tem que esperar e enxergar o que a primeira gravou.
 */
class ConcorrenciaTest {

    private final Cenario c = new Cenario().comCatalogo();

    @Test
    void doisFuncionariosEnviandoJuntosNaoApagamAListaUmDoOutro() throws Exception {
        ContagemId id = c.contagem.abrir(c.restaurante, "João");
        c.listas.enviarLista(c.restaurante, id, c.maria, List.of(c.arroz));
        c.listas.enviarLista(c.restaurante, id, c.pedro, List.of(c.tomate));
        List<String> eventos = Collections.synchronizedList(new ArrayList<>());

        emDuasPontas(
                leituraFeita -> c.banco.transacao.runInTransaction(() -> {
                    Contagem contagem = c.banco.contagens.findByTokenDeLista("tok1").orElseThrow().valor();
                    eventos.add("primeira leu");
                    leituraFeita.run();
                    dormirMeioSegundo();
                    contagem.receberLista("tok1", Map.of(c.arroz, dec("13")), c.relogio.instant());
                    c.banco.contagens.save(c.restaurante, contagem);
                    eventos.add("primeira gravou");
                }),
                () -> c.banco.transacao.runInTransaction(() -> {
                    Contagem contagem = c.banco.contagens.findByTokenDeLista("tok2").orElseThrow().valor();
                    eventos.add("segunda leu");
                    contagem.receberLista("tok2", Map.of(c.tomate, dec("4")), c.relogio.instant());
                    c.banco.contagens.save(c.restaurante, contagem);
                }));

        assertThat(eventos).containsExactly("primeira leu", "primeira gravou", "segunda leu");
        Contagem final_ = c.banco.contagens.findById(c.restaurante, id).orElseThrow();
        assertThat(final_.listas()).extracting(lista -> lista.status())
                .containsExactly(StatusListaDeContagem.RECEBIDA, StatusListaDeContagem.RECEBIDA);
        assertThat(final_.listaPorToken("tok1").orElseThrow().quantidadesInformadas()).containsKey(c.arroz);
        assertThat(final_.listaPorToken("tok2").orElseThrow().quantidadesInformadas()).containsKey(c.tomate);
    }

    @Test
    void doisFornecedoresRespondendoJuntosNaoApagamARespostaUmDoOutro() throws Exception {
        CotacaoId id = c.rodadaEnviada(Map.of(c.tomate, "7.7"));
        String tokenDoAtacado = c.tokenDe(id, c.atacado);
        String tokenDoHortifruti = c.tokenDe(id, c.hortifruti);
        List<String> eventos = Collections.synchronizedList(new ArrayList<>());

        emDuasPontas(
                leituraFeita -> c.banco.transacao.runInTransaction(() -> {
                    Cotacao cotacao = c.banco.cotacoes.findByToken(tokenDoAtacado).orElseThrow().valor();
                    eventos.add("primeira leu");
                    leituraFeita.run();
                    dormirMeioSegundo();
                    cotacao.registrarResposta(c.atacado,
                            List.of(RespostaItem.comPreco(c.tomate, dec("45.00"))), c.relogio.instant());
                    c.banco.cotacoes.save(c.restaurante, cotacao);
                    eventos.add("primeira gravou");
                }),
                () -> c.banco.transacao.runInTransaction(() -> {
                    Cotacao cotacao = c.banco.cotacoes.findByToken(tokenDoHortifruti).orElseThrow().valor();
                    eventos.add("segunda leu");
                    cotacao.registrarResposta(c.hortifruti,
                            List.of(RespostaItem.comPreco(c.tomate, dec("50.00"))), c.relogio.instant());
                    c.banco.cotacoes.save(c.restaurante, cotacao);
                }));

        assertThat(eventos).containsExactly("primeira leu", "primeira gravou", "segunda leu");
        Cotacao final_ = c.banco.cotacoes.findById(c.restaurante, id).orElseThrow();
        assertThat(final_.quantidadeQueResponderam()).isEqualTo(2);
        assertThat(final_.fornecedor(c.atacado).orElseThrow().itens().getFirst().precoUnitario())
                .isEqualTo(dec("45.00"));
        assertThat(final_.fornecedor(c.hortifruti).orElseThrow().itens().getFirst().precoUnitario())
                .isEqualTo(dec("50.00"));
    }

    /**
     * Roda a primeira ponta numa thread, que avisa quando já leu; a segunda só
     * começa depois do aviso.
     */
    private static void emDuasPontas(Consumer<Runnable> primeira, Runnable segunda) throws Exception {
        CountDownLatch primeiraLeu = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> a = executor.submit(() -> primeira.accept(primeiraLeu::countDown));
            Future<?> b = executor.submit(() -> {
                try {
                    primeiraLeu.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                segunda.run();
            });
            a.get(60, TimeUnit.SECONDS);
            b.get(60, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }

    private static void dormirMeioSegundo() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
