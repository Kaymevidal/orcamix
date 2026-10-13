package br.com.kvmsystem.orcamix.application.teste;

import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;

import java.util.List;

/**
 * O histórico de preços com uma leitura que só o teste precisa: tudo o que foi
 * gravado para um restaurante. Fica fora da porta porque o produto não lê assim.
 */
public interface HistoricoParaConferir extends HistoricoPrecoRepository {

    List<HistoricoPreco> todos(EstabelecimentoId estabelecimento);
}
