package br.com.kvmsystem.orcamix.web.apresentacao;

import br.com.kvmsystem.orcamix.application.cotacao.CotacaoParaResponder;
import br.com.kvmsystem.orcamix.application.cotacao.PrecoInformado;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lê o formulário de preços de um fornecedor — o mesmo na página do link e na
 * tela em que o restaurante lança o que ele respondeu pelo WhatsApp. Só os
 * itens da parte dele são lidos: campo de outro item é ignorado.
 */
public final class FormularioDePrecos {

    private FormularioDePrecos() {
    }

    public static List<PrecoInformado> ler(CotacaoParaResponder cotacao, Map<String, String> campos,
                                           Erro seIlegivel) {
        List<PrecoInformado> precos = new ArrayList<>();
        for (CotacaoParaResponder.ItemParaCotar item : cotacao.itens()) {
            String id = item.item().valor().toString();
            precos.add(new PrecoInformado(
                    new ItemId(item.item().valor()),
                    Numeros.decimal(campos.get("preco_" + id), seIlegivel),
                    campos.containsKey("naotenho_" + id),
                    campos.get("obs_" + id)));
        }
        return precos;
    }
}
