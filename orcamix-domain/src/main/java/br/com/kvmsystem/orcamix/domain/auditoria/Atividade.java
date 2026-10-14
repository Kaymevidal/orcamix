package br.com.kvmsystem.orcamix.domain.auditoria;

import br.com.kvmsystem.orcamix.domain.Validacoes;

import java.time.Instant;
import java.util.Objects;

/**
 * Uma linha da trilha de auditoria: quem fez o quê, e quando. Nasce pronta e
 * nunca muda — não há método que altere nada. Uma trilha que se edita não
 * prova coisa nenhuma.
 *
 * @param detalhe o que mudou, em português, para o responsável ler. Sem
 *                telefone, e-mail, senha ou token
 */
public record Atividade(AtividadeId id, Instant quando, Autor autor, TipoDeAtividade tipo, String detalhe) {

    public static final int TAMANHO_MAXIMO_DO_DETALHE = 500;

    public Atividade {
        Objects.requireNonNull(id, "id é obrigatório");
        Objects.requireNonNull(quando, "quando é obrigatório");
        Objects.requireNonNull(autor, "autor é obrigatório");
        Objects.requireNonNull(tipo, "tipo é obrigatório");
        detalhe = Validacoes.exigirTexto(detalhe, "detalhe");
        if (detalhe.length() > TAMANHO_MAXIMO_DO_DETALHE) {
            throw new IllegalArgumentException(
                    "detalhe passa de " + TAMANHO_MAXIMO_DO_DETALHE + " caracteres: " + detalhe.length());
        }
    }

    /**
     * Uma atividade nova. Detalhe longo demais é cortado com reticências em vez
     * de impedir a ação: perder o fim de uma descrição é melhor que não poder
     * cadastrar o item.
     */
    public static Atividade registrar(Instant quando, Autor autor, TipoDeAtividade tipo, String detalhe) {
        String texto = Validacoes.exigirTexto(detalhe, "detalhe");
        if (texto.length() > TAMANHO_MAXIMO_DO_DETALHE) {
            int corte = TAMANHO_MAXIMO_DO_DETALHE - 1;
            if (Character.isHighSurrogate(texto.charAt(corte - 1))) {
                corte--;
            }
            texto = texto.substring(0, corte) + "…";
        }
        return new Atividade(AtividadeId.novo(), quando, autor, tipo, texto);
    }
}
