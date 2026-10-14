package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cotacao.ConviteDeCotacao;
import br.com.kvmsystem.orcamix.application.cotacao.Painel;
import br.com.kvmsystem.orcamix.application.cotacao.PainelDeComparacao;
import br.com.kvmsystem.orcamix.application.cotacao.RodadaDeCotacao;
import br.com.kvmsystem.orcamix.application.cotacao.RodadaPreparada;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.pedido.FechamentoDePedidos;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.domain.comparacao.EconomiaNoTotal;
import br.com.kvmsystem.orcamix.domain.comparacao.Escolha;
import br.com.kvmsystem.orcamix.domain.comparacao.OfertaItem;
import br.com.kvmsystem.orcamix.domain.comparacao.ResultadoComparacao;
import br.com.kvmsystem.orcamix.domain.comparacao.ResumoFornecedor;
import br.com.kvmsystem.orcamix.domain.comparacao.SituacaoOferta;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.StatusCotacao;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Passos 2 a 7 da semana: gerar a cotação a partir da contagem, mandar o link
 * a cada fornecedor, acompanhar as respostas e escolher de quem comprar. Aqui
 * o restaurante vê preço por unidade <b>e</b> totais — o fornecedor nunca vê.
 */
@Controller
class CotacaoController {

    /** Uma coluna do painel: um fornecedor, os números dele e o link para reenviar. */
    public record ColunaDoFornecedor(FornecedorId id, String nome, ResumoFornecedor resumo, URI linkWhatsapp) {
    }

    /**
     * Uma oferta no painel. {@code oferta} é nula quando o fornecedor não vende o item.
     */
    public record CelulaDaOferta(FornecedorId fornecedor, OfertaItem oferta, boolean escolhida,
                                 boolean melhorPreco) {

        public boolean vende() {
            return oferta != null;
        }

        public boolean cotada() {
            return oferta != null && oferta.situacao() == SituacaoOferta.COTADA;
        }

        public boolean indisponivel() {
            return oferta != null && oferta.situacao() == SituacaoOferta.INDISPONIVEL;
        }

        /** Preço do último pedido, de um fornecedor que ainda não respondeu. */
        public boolean estimada() {
            return oferta != null && oferta.situacao() == SituacaoOferta.SEM_RESPOSTA && oferta.temPreco();
        }

        public boolean semResposta() {
            return oferta != null && oferta.situacao() == SituacaoOferta.SEM_RESPOSTA && !oferta.temPreco();
        }

        /** O usuário pode escolher este fornecedor: tem preço (cotado ou estimado) e não é o atual. */
        public boolean podeEscolher() {
            return oferta != null && oferta.temPreco() && !escolhida;
        }
    }

    public record LinhaDoPainel(Item item, List<CelulaDaOferta> celulas, Escolha escolha, String fornecedorEscolhido,
                                BigDecimal diferencaParaSugestao, EconomiaNoTotal economia, String fornecedorDaEconomia) {

        public boolean semOferta() {
            return escolha == null;
        }

        public boolean trocada() {
            return escolha != null && escolha.manual();
        }
    }

    private final RodadaDeCotacao rodada;
    private final PainelDeComparacao painel;
    private final FechamentoDePedidos fechamento;
    private final EstabelecimentoRepository estabelecimentos;

    CotacaoController(RodadaDeCotacao rodada, PainelDeComparacao painel, FechamentoDePedidos fechamento,
                      EstabelecimentoRepository estabelecimentos) {
        this.rodada = rodada;
        this.painel = painel;
        this.fechamento = fechamento;
        this.estabelecimentos = estabelecimentos;
    }

    /** Monta a rodada a partir da contagem fechada e o prazo que o usuário escolheu. */
    @PostMapping("/cotacao/preparar")
    String preparar(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam UUID contagem,
                    @RequestParam String prazo, RedirectAttributes flash) {
        EstabelecimentoId restaurante = usuario.restaurante();
        Estabelecimento dono = estabelecimentos.findById(restaurante).orElseThrow(() ->
                new ErroDeAplicacao(Erro.ESTABELECIMENTO_NAO_ENCONTRADO, "estabelecimento " + restaurante));
        RodadaPreparada preparada = rodada.preparar(restaurante, new ContagemId(contagem),
                prazoEm(prazo, dono.fuso()));
        List<String> avisos = new ArrayList<>();
        if (!preparada.itensSemContagem().isEmpty()) {
            avisos.add(preparada.itensSemContagem().size() + " item(ns) ficaram de fora porque não foram contados: "
                    + nomes(preparada.itensSemContagem()) + ".");
        }
        if (!preparada.itensSemFornecedor().isEmpty()) {
            avisos.add("Nenhum fornecedor vende: " + nomes(preparada.itensSemFornecedor())
                    + ". Vincule esses itens a um fornecedor para cotá-los.");
        }
        flash.addFlashAttribute("sucesso", "Cotação montada com " + preparada.quantidadeItens() + " item(ns) para "
                + preparada.quantidadeFornecedores() + " fornecedor(es). Confira e envie.");
        flash.addFlashAttribute("avisos", avisos);
        return "redirect:/cotacao";
    }

    @GetMapping("/cotacao")
    String cotacao(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        Optional<CotacaoId> emAndamento = rodada.emAndamento(restaurante);
        if (emAndamento.isEmpty()) {
            return "redirect:/semana";
        }
        preencher(modelo, restaurante, emAndamento.get());
        modelo.addAttribute("menu", "cotacao");
        return "cotacao";
    }

    @PostMapping("/cotacao/{id}/enviar")
    String enviar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                  RedirectAttributes flash) {
        rodada.enviar(usuario.restaurante(), new CotacaoId(id));
        flash.addFlashAttribute("sucesso",
                "Cotação pronta. Toque em \"Enviar no WhatsApp\" ao lado de cada fornecedor.");
        return "redirect:/cotacao";
    }

    /** Troca o fornecedor de um item. Com htmx, devolve só o painel atualizado. */
    @PostMapping("/cotacao/{id}/troca")
    String trocar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                  @RequestParam UUID item, @RequestParam UUID fornecedor,
                  @RequestHeader(value = "HX-Request", required = false) String htmx, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        painel.trocarFornecedor(restaurante, new CotacaoId(id), new ItemId(item), new FornecedorId(fornecedor));
        return respostaDoPainel(restaurante, id, htmx, modelo);
    }

    @PostMapping("/cotacao/{id}/troca/desfazer")
    String desfazerTroca(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                         @RequestParam UUID item,
                         @RequestHeader(value = "HX-Request", required = false) String htmx, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        painel.desfazerTroca(restaurante, new CotacaoId(id), new ItemId(item));
        return respostaDoPainel(restaurante, id, htmx, modelo);
    }

    @PostMapping("/cotacao/{id}/pedidos")
    String gerarPedidos(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                        RedirectAttributes flash) {
        fechamento.gerarPedidos(usuario.restaurante(), new CotacaoId(id));
        flash.addFlashAttribute("sucesso",
                "Pedidos gerados. Confira cada um e envie pelo WhatsApp.");
        return "redirect:/pedidos";
    }

    private String respostaDoPainel(EstabelecimentoId restaurante, UUID id, String htmx, Model modelo) {
        if (htmx == null) {
            return "redirect:/cotacao#painel";
        }
        preencher(modelo, restaurante, new CotacaoId(id));
        return "cotacao :: painel";
    }

    private void preencher(Model modelo, EstabelecimentoId restaurante, CotacaoId id) {
        Painel atual = painel.montar(restaurante, id);
        ResultadoComparacao comparacao = atual.comparacao();

        Map<FornecedorId, URI> links = new HashMap<>();
        if (atual.status() != StatusCotacao.RASCUNHO) {
            for (ConviteDeCotacao convite : rodada.convites(restaurante, id)) {
                links.put(convite.fornecedor(), convite.linkWhatsapp());
            }
        }

        List<ColunaDoFornecedor> colunas = comparacao.resumoPorFornecedor().stream()
                .map(resumo -> new ColunaDoFornecedor(resumo.fornecedor(), nomeDe(atual, resumo.fornecedor()),
                        resumo, links.get(resumo.fornecedor())))
                .toList();

        List<ItemId> idsDosItens = new ArrayList<>();
        comparacao.escolhas().forEach(escolha -> idsDosItens.add(escolha.item()));
        idsDosItens.addAll(comparacao.itensSemOferta());
        List<LinhaDoPainel> linhas = idsDosItens.stream()
                .map(item -> linha(atual, comparacao, colunas, item))
                .sorted(Comparator.comparing(linha -> linha.item().descricao(), String.CASE_INSENSITIVE_ORDER))
                .toList();

        modelo.addAttribute("painel", atual);
        modelo.addAttribute("colunas", colunas);
        modelo.addAttribute("linhas", linhas);
        modelo.addAttribute("resumo", comparacao.resumo());
        modelo.addAttribute("economias", comparacao.economiasNoTotal());
        modelo.addAttribute("rascunho", atual.status() == StatusCotacao.RASCUNHO);
        modelo.addAttribute("trocasDescartadas", atual.trocasDescartadas().stream()
                .map(item -> atual.itens().get(item).descricao()).sorted().toList());
        modelo.addAttribute("itensSemOferta", comparacao.itensSemOferta().stream()
                .map(item -> atual.itens().get(item).descricao()).sorted().toList());
    }

    private static LinhaDoPainel linha(Painel painel, ResultadoComparacao comparacao,
                                       List<ColunaDoFornecedor> colunas, ItemId itemId) {
        Item item = painel.itens().get(itemId);
        Optional<Escolha> escolha = comparacao.escolha(itemId);
        List<OfertaItem> ofertas = comparacao.ofertas(itemId);
        BigDecimal melhorPrecoCotado = ofertas.stream()
                .filter(oferta -> oferta.situacao() == SituacaoOferta.COTADA)
                .map(OfertaItem::precoUnitario)
                .min(BigDecimal::compareTo)
                .orElse(null);
        List<CelulaDaOferta> celulas = colunas.stream()
                .map(coluna -> {
                    OfertaItem oferta = ofertas.stream()
                            .filter(candidata -> candidata.fornecedor().equals(coluna.id()))
                            .findFirst()
                            .orElse(null);
                    boolean escolhida = escolha.isPresent() && escolha.get().fornecedor().equals(coluna.id());
                    boolean melhor = oferta != null && oferta.situacao() == SituacaoOferta.COTADA
                            && oferta.precoUnitario().compareTo(melhorPrecoCotado) == 0;
                    return new CelulaDaOferta(coluna.id(), oferta, escolhida, melhor);
                })
                .toList();
        Optional<EconomiaNoTotal> economia = comparacao.economiaNoTotal(itemId);
        return new LinhaDoPainel(item, celulas, escolha.orElse(null),
                escolha.map(e -> nomeDe(painel, e.fornecedor())).orElse(null),
                comparacao.diferencaParaSugestao(itemId),
                economia.orElse(null),
                economia.map(e -> nomeDe(painel, e.alternativa().fornecedor())).orElse(null));
    }

    private static String nomeDe(Painel painel, FornecedorId fornecedor) {
        Fornecedor encontrado = painel.fornecedores().get(fornecedor);
        return encontrado == null ? "Fornecedor" : encontrado.nome();
    }

    private static java.time.Instant prazoEm(String digitado, ZoneId fuso) {
        try {
            return LocalDateTime.parse(digitado.strip()).atZone(fuso).toInstant();
        } catch (DateTimeParseException e) {
            throw new ErroDeAplicacao(Erro.PRAZO_INVALIDO, "prazo digitado: " + digitado, e);
        }
    }

    private static String nomes(List<Item> itens) {
        return itens.stream().map(Item::descricao).sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(java.util.stream.Collectors.joining(", "));
    }
}
