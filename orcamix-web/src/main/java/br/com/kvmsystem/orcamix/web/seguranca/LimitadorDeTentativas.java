package br.com.kvmsystem.orcamix.web.seguranca;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conta ocorrências por chave (um IP, um e-mail) numa janela de tempo que anda:
 * só valem as dos últimos {@code janela}. Serve para o limite de tentativas de
 * login e o limite de requisições das páginas por link.
 *
 * <p>Fica na memória do processo, o que basta para uma instância só — a do plano
 * gratuito. Com mais de uma instância, o contador passa a ser por instância e
 * precisa ir para um armazenamento compartilhado.
 *
 * <p>A memória é limitada: passando de {@code maximoDeChaves}, descarta as
 * chaves com atividade mais antiga, então um ataque com milhares de origens
 * diferentes não derruba o servidor por falta de memória.
 */
public final class LimitadorDeTentativas {

    private final Clock relogio;
    private final Duration janela;
    private final int maximoDeChaves;
    private final ConcurrentHashMap<String, ArrayDeque<Instant>> ocorrencias = new ConcurrentHashMap<>();

    public LimitadorDeTentativas(Clock relogio, Duration janela, int maximoDeChaves) {
        this.relogio = relogio;
        this.janela = janela;
        this.maximoDeChaves = maximoDeChaves;
    }

    /** Anota uma ocorrência agora para a chave. */
    public void registrar(String chave) {
        Instant agora = relogio.instant();
        ocorrencias.compute(chave, (k, atual) -> {
            ArrayDeque<Instant> fila = atual == null ? new ArrayDeque<>() : atual;
            descartarAntigas(fila, agora);
            fila.addLast(agora);
            return fila;
        });
        if (ocorrencias.size() > maximoDeChaves) {
            limparExcesso(agora);
        }
    }

    /** Quantas ocorrências a chave tem dentro da janela. */
    public int contar(String chave) {
        Instant agora = relogio.instant();
        int[] total = {0};
        ocorrencias.computeIfPresent(chave, (k, fila) -> {
            descartarAntigas(fila, agora);
            total[0] = fila.size();
            return fila.isEmpty() ? null : fila;
        });
        return total[0];
    }

    /** A chave já tem {@code maximo} ocorrências ou mais na janela. */
    public boolean atingiu(String chave, int maximo) {
        return contar(chave) >= maximo;
    }

    /** Esquece a chave: depois de um login certo, as senhas erradas anteriores não contam mais. */
    public void limpar(String chave) {
        ocorrencias.remove(chave);
    }

    private void descartarAntigas(ArrayDeque<Instant> fila, Instant agora) {
        Instant limite = agora.minus(janela);
        while (!fila.isEmpty() && !fila.peekFirst().isAfter(limite)) {
            fila.removeFirst();
        }
    }

    private void limparExcesso(Instant agora) {
        ocorrencias.entrySet().removeIf(entrada -> {
            synchronized (entrada.getValue()) {
                descartarAntigas(entrada.getValue(), agora);
                return entrada.getValue().isEmpty();
            }
        });
        int excesso = ocorrencias.size() - maximoDeChaves;
        if (excesso > 0) {
            ocorrencias.entrySet().stream()
                    .sorted(Comparator.comparing(entrada -> {
                        Instant ultima = entrada.getValue().peekLast();
                        return ultima == null ? Instant.MIN : ultima;
                    }))
                    .limit(excesso)
                    .map(java.util.Map.Entry::getKey)
                    .toList()
                    .forEach(ocorrencias::remove);
        }
    }
}
