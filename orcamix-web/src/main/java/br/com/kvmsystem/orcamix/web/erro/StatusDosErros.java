package br.com.kvmsystem.orcamix.web.erro;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import org.springframework.http.HttpStatus;

/** O código HTTP de cada erro do catálogo: o que não existe é 404, o que acabou é 410, o resto é pedido inválido. */
public final class StatusDosErros {

    private StatusDosErros() {
    }

    public static HttpStatus de(Erro erro) {
        return switch (erro) {
            case ITEM_NAO_ENCONTRADO, FORNECEDOR_NAO_ENCONTRADO, FUNCIONARIO_NAO_ENCONTRADO,
                 USUARIO_NAO_ENCONTRADO, ESTABELECIMENTO_NAO_ENCONTRADO, CONTAGEM_NAO_ENCONTRADA,
                 LISTA_NAO_ENCONTRADA, COTACAO_NAO_ENCONTRADA, PEDIDO_NAO_ENCONTRADO, LINK_INVALIDO,
                 FORNECEDOR_FORA_DA_COTACAO ->
                    HttpStatus.NOT_FOUND;
            case LINK_ENCERRADO, PRAZO_ENCERRADO -> HttpStatus.GONE;
            default -> HttpStatus.BAD_REQUEST;
        };
    }
}
