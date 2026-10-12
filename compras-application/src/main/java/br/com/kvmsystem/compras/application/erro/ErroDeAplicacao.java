package br.com.kvmsystem.compras.application.erro;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Erro que vira diálogo para o usuário: o que aconteceu, o que fazer e um
 * código curto. O detalhe técnico vai para o log e para o botão "copiar detalhes".
 */
public final class ErroDeAplicacao extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Erro erro;
    private final String detalhe;

    public ErroDeAplicacao(Erro erro, String detalhe) {
        this(erro, detalhe, null);
    }

    public ErroDeAplicacao(Erro erro, String detalhe, Throwable causa) {
        super(Objects.requireNonNull(erro, "erro é obrigatório").codigo() + " " + erro.mensagem()
                + (detalhe == null ? "" : " — " + detalhe), causa);
        this.erro = erro;
        this.detalhe = detalhe;
    }

    /**
     * Executa uma operação que monta entidades com dados digitados pelo usuário.
     * Invariante violada no domínio vira {@link Erro#DADOS_INVALIDOS}.
     */
    public static <T> T validando(Supplier<T> operacao) {
        try {
            return operacao.get();
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, e.getMessage(), e);
        }
    }

    public static void validando(Runnable operacao) {
        validando(() -> {
            operacao.run();
            return null;
        });
    }

    public Erro erro() {
        return erro;
    }

    public String codigo() {
        return erro.codigo();
    }

    public String mensagem() {
        return erro.mensagem();
    }

    public String comoResolver() {
        return erro.comoResolver();
    }

    /** Detalhe técnico para o suporte. Pode ser nulo. */
    public String detalhe() {
        return detalhe;
    }
}
