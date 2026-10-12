package br.com.kvmsystem.compras.application.teste;

import br.com.kvmsystem.compras.application.port.CotacaoParaPublicar;
import br.com.kvmsystem.compras.application.port.CotacaoRelayClient;
import br.com.kvmsystem.compras.application.port.RelayIndisponivelException;
import br.com.kvmsystem.compras.application.port.RespostaFornecedor;
import br.com.kvmsystem.compras.domain.cotacao.CotacaoId;
import br.com.kvmsystem.compras.domain.cotacao.RespostaItem;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Relay de mentira: guarda o que foi publicado, devolve respostas preparadas e pode sair do ar. */
public final class RelayFalso implements CotacaoRelayClient {

    public boolean foraDoAr;
    public final List<CotacaoParaPublicar> publicadas = new ArrayList<>();
    public final List<CotacaoId> encerradas = new ArrayList<>();
    private final Map<CotacaoId, Map<FornecedorId, RespostaFornecedor>> respostas = new HashMap<>();
    private int proximoToken = 1;

    @Override
    public Map<FornecedorId, String> publicar(CotacaoParaPublicar cotacao) {
        verificarNoAr();
        publicadas.add(cotacao);
        Map<FornecedorId, String> tokens = new LinkedHashMap<>();
        cotacao.fornecedores().forEach(f -> tokens.put(f.fornecedor(), "tok" + proximoToken++));
        return tokens;
    }

    @Override
    public List<RespostaFornecedor> buscarRespostas(CotacaoId cotacao) {
        verificarNoAr();
        return List.copyOf(respostas.getOrDefault(cotacao, Map.of()).values());
    }

    @Override
    public void encerrar(CotacaoId cotacao) {
        verificarNoAr();
        encerradas.add(cotacao);
        respostas.remove(cotacao);
    }

    @Override
    public URI linkPublico(String token) {
        return URI.create("https://relay.teste/c/" + token);
    }

    /** Simula o fornecedor preenchendo a página. Responder de novo substitui a resposta anterior. */
    public void fornecedorResponde(CotacaoId cotacao, FornecedorId fornecedor, Instant quando, RespostaItem... itens) {
        respostas.computeIfAbsent(cotacao, c -> new LinkedHashMap<>())
                .put(fornecedor, new RespostaFornecedor(fornecedor, quando, List.of(itens)));
    }

    private void verificarNoAr() {
        if (foraDoAr) {
            throw new RelayIndisponivelException("sem conexão (teste)");
        }
    }
}
