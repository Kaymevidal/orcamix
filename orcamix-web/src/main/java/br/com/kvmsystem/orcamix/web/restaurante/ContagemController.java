package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.contagem.ContagemDeEstoque;
import br.com.kvmsystem.orcamix.application.contagem.ListaParaRevisar;
import br.com.kvmsystem.orcamix.application.contagem.ListasDeContagem;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.StatusListaDeContagem;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.necessidade.ResultadoNecessidade;
import br.com.kvmsystem.orcamix.web.apresentacao.Numeros;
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
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * O passo 1 da semana: contar o estoque, direto ou dividindo os itens em
 * listas que os funcionários contam pelo celular, e revisar o que voltou.
 */
@Controller
class ContagemController {

    private static final String SEM_LOCAL = "Sem local definido";

    /**
     * Uma linha da tela de contagem.
     *
     * @param quantidade o que está contado, ou nulo se o item ainda não foi contado
     * @param listaDe    nome de quem recebeu o item para contar, ou nulo se ninguém
     */
    public record LinhaDaContagem(Item item, BigDecimal quantidade, String listaDe,
                                  StatusListaDeContagem statusDaLista) {

        public boolean contada() {
            return quantidade != null;
        }

        public boolean emLista() {
            return listaDe != null;
        }
    }

    public record GrupoDeLocal(String local, List<LinhaDaContagem> linhas) {
    }

    private final ContagemDeEstoque contagem;
    private final ListasDeContagem listas;
    private final CadastroDeItens itens;
    private final CadastroDeFuncionarios funcionarios;
    private final AndamentoDaSemana andamento;
    private final EstabelecimentoRepository estabelecimentos;
    private final Clock relogio;

    ContagemController(ContagemDeEstoque contagem, ListasDeContagem listas, CadastroDeItens itens,
                       CadastroDeFuncionarios funcionarios, AndamentoDaSemana andamento,
                       EstabelecimentoRepository estabelecimentos, Clock relogio) {
        this.estabelecimentos = estabelecimentos;
        this.relogio = relogio;
        this.contagem = contagem;
        this.listas = listas;
        this.itens = itens;
        this.funcionarios = funcionarios;
        this.andamento = andamento;
    }

    @GetMapping("/contagem")
    String abrirTela(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        modelo.addAttribute("menu", "contagem");
        Optional<Contagem> aberta = contagem.contagemAberta(restaurante);
        if (aberta.isEmpty()) {
            modelo.addAttribute("contagem", null);
            return "contagem";
        }
        Contagem atual = aberta.get();
        List<ListaParaRevisar> listasDaContagem = listas.listas(restaurante, atual.id());
        List<LinhaDaContagem> linhas = linhas(restaurante, atual, listasDaContagem);

        Map<String, List<LinhaDaContagem>> porLocal = new LinkedHashMap<>();
        linhas.stream()
                .sorted(Comparator
                        .comparing((LinhaDaContagem linha) -> localDe(linha.item()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(linha -> linha.item().descricao(), String.CASE_INSENSITIVE_ORDER))
                .forEach(linha -> porLocal.computeIfAbsent(localDe(linha.item()), local -> new java.util.ArrayList<>())
                        .add(linha));
        List<GrupoDeLocal> grupos = porLocal.entrySet().stream()
                .map(entrada -> new GrupoDeLocal(entrada.getKey(), entrada.getValue()))
                .toList();

        long contados = linhas.stream().filter(LinhaDaContagem::contada).count();
        modelo.addAttribute("contagem", atual);
        modelo.addAttribute("grupos", grupos);
        modelo.addAttribute("itensLivres", linhas.stream().filter(linha -> !linha.emLista())
                .map(LinhaDaContagem::item).toList());
        modelo.addAttribute("listas", listasDaContagem);
        modelo.addAttribute("funcionarios", funcionarios.listarAtivos(restaurante));
        modelo.addAttribute("totalDeItens", linhas.size());
        modelo.addAttribute("itensContados", contados);
        modelo.addAttribute("listasAguardando", listasDaContagem.stream()
                .filter(lista -> lista.status() == StatusListaDeContagem.RECEBIDA).count());
        return "contagem";
    }

    @PostMapping("/contagem/abrir")
    String abrir(@AuthenticationPrincipal UsuarioDaSessao usuario, RedirectAttributes flash) {
        contagem.abrir(usuario.restaurante(), usuario.nome());
        flash.addFlashAttribute("sucesso", "Contagem aberta. Lance as quantidades ou mande listas para os funcionários.");
        return "redirect:/contagem";
    }

    /** Lança a quantidade de um item. Com htmx, devolve só a linha atualizada. */
    @PostMapping("/contagem/{id}/itens/{item}")
    String registrar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                     @PathVariable UUID item, @RequestParam(required = false) String quantidade,
                     @RequestHeader(value = "HX-Request", required = false) String htmx, Model modelo) {
        BigDecimal valor = Numeros.decimal(quantidade, Erro.NUMERO_INVALIDO);
        if (valor == null) {
            throw new ErroDeAplicacao(Erro.NUMERO_INVALIDO, "quantidade em branco");
        }
        EstabelecimentoId restaurante = usuario.restaurante();
        contagem.registrar(restaurante, new ContagemId(id), new ItemId(item), valor);
        return respostaDaLinha(restaurante, id, item, htmx, modelo);
    }

    @PostMapping("/contagem/{id}/itens/{item}/desfazer")
    String desfazer(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                    @PathVariable UUID item,
                    @RequestHeader(value = "HX-Request", required = false) String htmx, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        contagem.desfazer(restaurante, new ContagemId(id), new ItemId(item));
        return respostaDaLinha(restaurante, id, item, htmx, modelo);
    }

    @PostMapping("/contagem/{id}/listas")
    String enviarLista(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                       @RequestParam UUID funcionario,
                       @RequestParam(name = "itens", required = false) List<UUID> itensDaLista,
                       RedirectAttributes flash) {
        List<ItemId> selecionados = itensDaLista == null
                ? List.of()
                : itensDaLista.stream().map(ItemId::new).toList();
        ListaParaRevisar lista = listas.enviarLista(usuario.restaurante(), new ContagemId(id),
                new FuncionarioId(funcionario), selecionados);
        flash.addFlashAttribute("sucesso", "Lista de " + lista.nomeFuncionario()
                + " criada. Toque em \"Enviar no WhatsApp\" para mandar o link.");
        return "redirect:/contagem";
    }

    @PostMapping("/contagem/{id}/listas/{lista}/aceitar")
    String aceitar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                   @PathVariable UUID lista, RedirectAttributes flash) {
        listas.aceitar(usuario.restaurante(), new ContagemId(id), new ListaDeContagemId(lista));
        flash.addFlashAttribute("sucesso", "Lista aceita: as quantidades entraram na contagem.");
        return "redirect:/contagem";
    }

    @PostMapping("/contagem/{id}/listas/{lista}/recontagem")
    String pedirRecontagem(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                           @PathVariable UUID lista, RedirectAttributes flash) {
        ListaParaRevisar nova = listas.pedirRecontagem(usuario.restaurante(), new ContagemId(id),
                new ListaDeContagemId(lista));
        flash.addFlashAttribute("sucesso", "Recontagem pedida para " + nova.nomeFuncionario()
                + ". O link antigo deixou de valer: envie o novo pelo WhatsApp.");
        return "redirect:/contagem";
    }

    @PostMapping("/contagem/{id}/fechar")
    String fechar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                  RedirectAttributes flash) {
        contagem.fechar(usuario.restaurante(), new ContagemId(id));
        flash.addFlashAttribute("sucesso", "Contagem fechada. Confira o que falta comprar e gere a cotação.");
        return "redirect:/contagem/" + id + "/necessidade";
    }

    /** Volta a contagem fechada para aberta, para corrigir antes de cotar (ou depois de cancelar a cotação). */
    @PostMapping("/contagem/{id}/reabrir")
    String reabrir(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                   RedirectAttributes flash) {
        contagem.reabrir(usuario.restaurante(), new ContagemId(id));
        flash.addFlashAttribute("sucesso", "Contagem reaberta. Corrija o que precisar e feche de novo.");
        return "redirect:/contagem";
    }

    /** O que falta comprar com o que foi contado, e o formulário que gera a cotação. */
    @GetMapping("/contagem/{id}/necessidade")
    String necessidade(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        ResultadoNecessidade resultado = contagem.necessidade(restaurante, new ContagemId(id));
        AndamentoDaSemana.Situacao situacao = andamento.situacao(restaurante);
        boolean podeGerarCotacao = situacao.etapa() == AndamentoDaSemana.Etapa.PRONTA_PARA_COTAR
                && id.equals(situacao.contagem().valor());
        modelo.addAttribute("contagemId", id);
        modelo.addAttribute("necessidade", resultado);
        modelo.addAttribute("podeGerarCotacao", podeGerarCotacao);
        modelo.addAttribute("prazoPadrao", prazoPadrao(restaurante));
        modelo.addAttribute("menu", "contagem");
        return "necessidade";
    }

    /** Amanhã às 18h, na hora do restaurante: o usuário só muda se quiser. */
    private String prazoPadrao(EstabelecimentoId restaurante) {
        ZoneId fuso = estabelecimentos.findById(restaurante).map(Estabelecimento::fuso).orElse(ZoneId.of("UTC"));
        LocalDateTime prazo = LocalDateTime.now(relogio.withZone(fuso))
                .plusDays(1).withHour(18).withMinute(0).withSecond(0).withNano(0);
        return prazo.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
    }

    private String respostaDaLinha(EstabelecimentoId restaurante, UUID contagemId, UUID item, String htmx,
                                   Model modelo) {
        if (htmx == null) {
            return "redirect:/contagem#item-" + item;
        }
        Contagem atual = contagem.contagemAberta(restaurante)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.CONTAGEM_NAO_ENCONTRADA, "contagem " + contagemId));
        LinhaDaContagem linha = linhas(restaurante, atual, listas.listas(restaurante, atual.id())).stream()
                .filter(candidata -> candidata.item().id().valor().equals(item))
                .findFirst()
                .orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + item));
        modelo.addAttribute("contagem", atual);
        modelo.addAttribute("linha", linha);
        return "contagem-linha :: linha";
    }

    /** Os itens ativos, cada um com o que foi contado e com quem está para contar. */
    private List<LinhaDaContagem> linhas(EstabelecimentoId restaurante, Contagem atual,
                                         List<ListaParaRevisar> listasDaContagem) {
        Map<ListaDeContagemId, ListaParaRevisar> revisaoPorLista = new HashMap<>();
        listasDaContagem.forEach(lista -> revisaoPorLista.put(lista.lista(), lista));
        Map<ItemId, ListaDeContagem> listaDoItem = new HashMap<>();
        for (ListaDeContagem lista : atual.listas()) {
            lista.itens().forEach(item -> listaDoItem.put(item, lista));
        }
        return itens.listarAtivos(restaurante).stream()
                .map(item -> {
                    ListaDeContagem lista = listaDoItem.get(item.id());
                    String dono = lista == null ? null : revisaoPorLista.get(lista.id()).nomeFuncionario();
                    return new LinhaDaContagem(item, atual.quantidadeContada(item.id()).orElse(null), dono,
                            lista == null ? null : lista.status());
                })
                .toList();
    }

    private static String localDe(Item item) {
        return item.localEstoque() == null ? SEM_LOCAL : item.localEstoque();
    }
}
