package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Conversa com o Relay. A Estação sempre inicia a conexão; o Relay nunca chama
 * a Estação. Todo método que vai à rede pode lançar
 * {@link RelayIndisponivelException} — e o programa segue funcionando sem ele.
 */
public interface CotacaoRelayClient {

    /**
     * Publica a rodada já separada por fornecedor.
     *
     * @return o token de cada fornecedor, que vira o link público
     */
    Map<FornecedorId, String> publicar(CotacaoParaPublicar cotacao);

    /** Todas as respostas que chegaram para a rodada. Aplicar de novo a mesma resposta não muda nada. */
    List<RespostaFornecedor> buscarRespostas(CotacaoId cotacao);

    /** Encerra a rodada no Relay e apaga os dados dela. */
    void encerrar(CotacaoId cotacao);

    /** O link que o fornecedor abre no celular. Não vai à rede. */
    URI linkPublico(String token);
}
