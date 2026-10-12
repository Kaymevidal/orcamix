package br.com.kvmsystem.compras.application.port;

/** O Relay não respondeu: sem internet, fora do ar ou demorou demais. */
public class RelayIndisponivelException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RelayIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public RelayIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
