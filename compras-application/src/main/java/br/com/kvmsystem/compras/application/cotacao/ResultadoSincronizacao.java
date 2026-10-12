package br.com.kvmsystem.compras.application.cotacao;

/**
 * O que a busca de respostas trouxe. Relay fora do ar não é erro: a coleta
 * pausa, o resto do programa segue, e a tela mostra um aviso discreto.
 *
 * @param relayDisponivel falso se o Relay não respondeu nesta tentativa
 * @param respostasNovas  respostas aplicadas agora (nova ou atualizada)
 */
public record ResultadoSincronizacao(boolean relayDisponivel, int respostasNovas,
                                     int fornecedoresQueResponderam, int totalFornecedores) {
}
