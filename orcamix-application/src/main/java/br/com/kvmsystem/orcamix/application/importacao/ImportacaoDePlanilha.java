package br.com.kvmsystem.orcamix.application.importacao;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A planilha que o restaurante já usa: cadastra os produtos que faltam e lança
 * o estoque contado na contagem aberta (abre uma, se não houver), para o
 * responsável revisar e fechar. Tudo numa transação: ou entra a planilha
 * inteira, ou nada.
 *
 * <p>Item já cadastrado não é alterado. A quantidade dele só entra se a unidade
 * da planilha for a do cadastro: 3 caixas lançadas num item em quilo comprariam
 * errado sem ninguém perceber.
 */
public final class ImportacaoDePlanilha {

    private final ItemRepository itens;
    private final ContagemRepository contagens;
    private final EstabelecimentoRepository estabelecimentos;
    private final TransactionRunner transacao;
    private final Clock relogio;
    private final RegistroDeAtividades registro;

    public ImportacaoDePlanilha(ItemRepository itens, ContagemRepository contagens,
                                EstabelecimentoRepository estabelecimentos, TransactionRunner transacao, Clock relogio,
                                RegistroDeAtividades registro) {
        this.itens = itens;
        this.contagens = contagens;
        this.estabelecimentos = estabelecimentos;
        this.transacao = transacao;
        this.relogio = relogio;
        this.registro = registro;
    }

    /** Como a importação reconhece que dois nomes são o mesmo item: sem diferença de maiúscula nem de espaços. */
    public static String chaveDoNome(String descricao) {
        return descricao.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public PlanilhaImportada importar(EstabelecimentoId estabelecimento, List<LinhaDaPlanilha> linhas,
                                      String responsavel) {
        if (linhas == null || linhas.isEmpty()) {
            throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, "planilha sem linhas");
        }
        return transacao.inTransaction(() -> {
            Map<String, Item> porNome = new HashMap<>();
            itens.findAll(estabelecimento).forEach(item -> porNome.put(chaveDoNome(item.descricao()), item));

            List<Item> novos = new ArrayList<>();
            List<String> jaCadastrados = new ArrayList<>();
            Map<ItemId, BigDecimal> quantidades = new LinkedHashMap<>();
            Map<ItemId, Item> itemDaQuantidade = new HashMap<>();
            List<String> avisos = new ArrayList<>();
            Set<String> vistos = new HashSet<>();

            for (LinhaDaPlanilha linha : linhas) {
                String chave = chaveDoNome(linha.descricao());
                if (!vistos.add(chave)) {
                    avisos.add(linha.descricao().strip() + ": aparece mais de uma vez na planilha; valeu a primeira.");
                    continue;
                }
                Item item = porNome.get(chave);
                if (item == null) {
                    if (linha.unidade() == null) {
                        throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, "item novo sem unidade: " + linha.descricao());
                    }
                    Item novo = ErroDeAplicacao.validando(() -> new Item(ItemId.novo(), linha.descricao(),
                            linha.unidade(), linha.categoria(), linha.localEstoque(),
                            linha.consumoSemanal() == null ? BigDecimal.ZERO : linha.consumoSemanal(), true));
                    novos.add(novo);
                    item = novo;
                } else {
                    jaCadastrados.add(item.descricao());
                    if (linha.quantidadeContada() != null && linha.unidade() != null
                            && linha.unidade() != item.unidade()) {
                        avisos.add(item.descricao() + ": a planilha está em " + linha.unidade().sigla()
                                + " e o cadastro em " + item.unidade().sigla() + "; a quantidade não foi lançada.");
                        continue;
                    }
                    if (linha.quantidadeContada() != null && !item.ativo()) {
                        avisos.add(item.descricao() + ": está desativado; a quantidade não foi lançada.");
                        continue;
                    }
                }
                if (linha.quantidadeContada() != null) {
                    if (linha.quantidadeContada().signum() < 0) {
                        throw new ErroDeAplicacao(Erro.QUANTIDADE_INVALIDA, linha.descricao());
                    }
                    quantidades.put(item.id(), linha.quantidadeContada());
                    itemDaQuantidade.put(item.id(), item);
                }
            }

            novos.forEach(item -> itens.save(estabelecimento, item));
            if (!novos.isEmpty()) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.ITENS_IMPORTADOS,
                        Detalhe.contagem(novos.size(), "item", "itens") + " da planilha: "
                                + String.join(", ", novos.stream().map(Item::descricao).toList()));
            }

            Optional<Contagem> contagem = quantidades.isEmpty() ? Optional.empty()
                    : Optional.of(contagemAberta(estabelecimento, responsavel));
            int lancadas = 0;
            if (contagem.isPresent()) {
                Contagem aberta = contagem.get();
                List<ItemId> emLista = aberta.itensEmOutraLista(List.copyOf(quantidades.keySet()));
                for (Map.Entry<ItemId, BigDecimal> quantidade : quantidades.entrySet()) {
                    Item item = itemDaQuantidade.get(quantidade.getKey());
                    if (emLista.contains(quantidade.getKey())) {
                        avisos.add(item.descricao() + ": está na lista de um funcionário nesta contagem; "
                                + "a quantidade dele vem pela lista.");
                        continue;
                    }
                    aberta.registrar(quantidade.getKey(), quantidade.getValue());
                    lancadas++;
                }
                contagens.save(estabelecimento, aberta);
                if (lancadas > 0) {
                    registro.peloUsuario(estabelecimento, TipoDeAtividade.QUANTIDADE_REGISTRADA,
                            Detalhe.contagem(lancadas, "quantidade lançada", "quantidades lançadas")
                                    + " pela planilha na contagem de " + Detalhe.data(aberta.data()));
                }
            }
            return new PlanilhaImportada(novos.stream().map(Item::descricao).toList(), jaCadastrados, lancadas,
                    contagem.map(Contagem::id), avisos);
        });
    }

    private Contagem contagemAberta(EstabelecimentoId estabelecimento, String responsavel) {
        Optional<Contagem> aberta = contagens.findAberta(estabelecimento);
        if (aberta.isPresent()) {
            return aberta.get();
        }
        Estabelecimento restaurante = estabelecimentos.findById(estabelecimento).orElseThrow(() ->
                new ErroDeAplicacao(Erro.ESTABELECIMENTO_NAO_ENCONTRADO, "estabelecimento " + estabelecimento));
        Contagem nova = Contagem.abrir(restaurante.hoje(relogio.instant()), responsavel);
        registro.peloUsuario(estabelecimento, TipoDeAtividade.CONTAGEM_ABERTA,
                "Contagem de " + Detalhe.data(nova.data()) + ", aberta pela importação da planilha");
        return nova;
    }
}
