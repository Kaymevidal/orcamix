package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cotacao.ConviteDeCotacao;
import br.com.kvmsystem.orcamix.application.cotacao.CotacaoParaResponder;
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
import br.com.kvmsystem.orcamix.web.apresentacao.FormularioDePrecos;
import br.com.kvmsystem.orcamix.web.erro.MensagemDeErro;
import br.com.kvmsystem.orcamix.web.erro.StatusDosErros;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import jakarta.servlet.http.HttpServletResponse;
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
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
        RodadaPreparada preparada = rodada.preparar(restaurante, new ContagemId(contagem),
                prazoEm(prazo, fusoDe(restaurante)));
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

    @PostMapping("/cotacao/{id}/prazo")
    String prorrogar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                     @RequestParam String prazo, RedirectAttributes flash) {
        EstabelecimentoId restaurante = usuario.restaurante();
        Instant novoPrazo = prazoEm(prazo, fusoDe(restaurante));
        rodada.prorrogar(restaurante, new CotacaoId(id), novoPrazo);
        flash.addFlashAttribute("sucesso", "Prazo mudado. Os links aceitam resposta até o novo prazo; "
                + "avise pelo WhatsApp quem ainda não respondeu.");
        return "redirect:/cotacao";
    }

    @PostMapping("/cotacao/{id}/cancelar")
    String cancelar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                    RedirectAttributes flash) {
        rodada.cancelar(usuario.restaurante(), new CotacaoId(id));
        flash.addFlashAttribute("sucesso", "Cotação cancelada. Os links dos fornecedores não aceitam mais "
                + "resposta. Gere uma cotação nova ou reabra a contagem para corrigir.");
        return "redirect:/semana";
    }

    /** O fornecedor respondeu pelo WhatsApp ou por telefone: o restaurante lança os preços por ele. */
    @GetMapping("/cotacao/{id}/fornecedores/{fornecedor}/precos")
    String lancarPrecos(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                        @PathVariable UUID fornecedor, Model modelo) {
        CotacaoParaResponder formulario = rodada.paraLancar(usuario.restaurante(), new CotacaoId(id),
                new FornecedorId(fornecedor));
        preencherLancamento(modelo, id, fornecedor, formulario, Map.of());
        return "lancar-precos";
    }

    @PostMapping("/cotacao/{id}/fornecedores/{fornecedor}/precos")
    String gravarPrecos(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                        @PathVariable UUID fornecedor, @RequestParam Map<String, String> campos, Model modelo,
                        HttpServletResponse resposta, RedirectAttributes flash) {
        EstabelecimentoId restaurante = usuario.restaurante();
        CotacaoParaResponder formulario = rodada.paraLancar(restaurante, new CotacaoId(id),
                new FornecedorId(fornecedor));
        try {
            rodada.lancarPrecos(restaurante, new CotacaoId(id), new FornecedorId(fornecedor),
                    FormularioDePrecos.ler(formulario, campos, Erro.NUMERO_INVALIDO));
        } catch (ErroDeAplicacao erro) {
            // volta para o formulário com o que foi digitado, para não perder o preenchimento
            resposta.setStatus(StatusDosErros.de(erro.erro()).value());
            preencherLancamento(modelo, id, fornecedor, formulario, campos);
            modelo.addAttribute("erro", MensagemDeErro.de(erro));
            return "lancar-precos";
        }
        flash.addFlashAttribute("sucesso", "Preços de " + formulario.nomeFornecedor() + " lançados.");
        return "redirect:/cotacao#painel";
    }

    private static void preencherLancamento(Model modelo, UUID cotacao, UUID fornecedor,
                                            CotacaoParaResponder formulario, Map<String, String> digitado) {
        modelo.addAttribute("cotacaoId", cotacao);
        modelo.addAttribute("fornecedorId", fornecedor);
        modelo.addAttribute("formulario", formulario);
        modelo.addAttribute("digitado", digitado);
        modelo.addAttribute("menu", "cotacao");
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
        modelo.addAttribute("prazoAtual", LocalDateTime.ofInstant(atual.prazoLimite(), fusoDe(restaurante))
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")));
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

    private ZoneId fusoDe(EstabelecimentoId restaurante) {
        return estabelecimentos.findById(restaurante).map(Estabelecimento::fuso).orElseThrow(() ->
                new ErroDeAplicacao(Erro.ESTABELECIMENTO_NAO_ENCONTRADO, "estabelecimento " + restaurante));
    }

    private static Instant prazoEm(String digitado, ZoneId fuso) {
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
