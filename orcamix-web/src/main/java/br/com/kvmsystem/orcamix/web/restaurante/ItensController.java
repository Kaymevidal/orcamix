package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.cadastro.ItensImportados;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.importacao.ImportacaoDePlanilha;
import br.com.kvmsystem.orcamix.application.importacao.PlanilhaImportada;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.web.apresentacao.AnaliseDePlanilha;
import br.com.kvmsystem.orcamix.web.apresentacao.LeitorDePlanilha;
import br.com.kvmsystem.orcamix.web.apresentacao.Numeros;
import br.com.kvmsystem.orcamix.web.apresentacao.PlanilhaDeItens;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Cadastro dos itens que o restaurante compra. Item nunca é apagado: só desativado. */
@Controller
class ItensController {

    /** O mesmo limite do multipart no application.properties; aqui para a mensagem sair em português. */
    static final long TAMANHO_MAXIMO_DA_PLANILHA = 5L * 1024 * 1024;

    private final CadastroDeItens cadastro;
    private final ImportacaoDePlanilha importacao;

    ItensController(CadastroDeItens cadastro, ImportacaoDePlanilha importacao) {
        this.cadastro = cadastro;
        this.importacao = importacao;
    }

    @GetMapping("/itens")
    String listar(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        List<Item> todos = cadastro.listarTodos(usuario.restaurante());
        modelo.addAttribute("ativos", todos.stream().filter(Item::ativo).toList());
        modelo.addAttribute("desativados", todos.stream().filter(item -> !item.ativo()).toList());
        modelo.addAttribute("unidades", Unidade.values());
        modelo.addAttribute("menu", "itens");
        return "itens";
    }

    @PostMapping("/itens")
    String cadastrar(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam String descricao,
                     @RequestParam Unidade unidade, @RequestParam(required = false) String categoria,
                     @RequestParam(required = false) String localEstoque,
                     @RequestParam(required = false) String consumoSemanal, RedirectAttributes flash) {
        cadastro.cadastrar(usuario.restaurante(), descricao, unidade, categoria, localEstoque,
                consumo(consumoSemanal));
        flash.addFlashAttribute("sucesso", "Item cadastrado: " + descricao.strip() + ".");
        return "redirect:/itens";
    }

    /** Vários itens de uma vez, colados da planilha. Linha com problema volta para corrigir; nenhuma entra. */
    @PostMapping("/itens/importar")
    String importar(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam String planilha, Model modelo,
                    HttpServletResponse resposta, RedirectAttributes flash) {
        PlanilhaDeItens.Leitura leitura = PlanilhaDeItens.ler(planilha);
        if (leitura.temProblema()) {
            resposta.setStatus(HttpStatus.BAD_REQUEST.value());
            listar(usuario, modelo);
            modelo.addAttribute("planilha", planilha);
            modelo.addAttribute("problemasDaPlanilha", leitura.problemas());
            return "itens";
        }
        ItensImportados importados = cadastro.importar(usuario.restaurante(), leitura.itens());
        flash.addFlashAttribute("sucesso", importados.cadastrados().size() + " item(ns) cadastrado(s).");
        if (!importados.repetidos().isEmpty()) {
            flash.addFlashAttribute("avisos", List.of("Já estavam no cadastro e ficaram como estavam: "
                    + String.join(", ", importados.repetidos()) + "."));
        }
        return "redirect:/itens";
    }

    /** A planilha que o restaurante já usa: o sistema lê, mostra o que entendeu e só cadastra depois da confirmação. */
    @PostMapping("/itens/planilha")
    String analisarPlanilha(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam MultipartFile arquivo,
                            Model modelo) throws IOException {
        if (arquivo.getSize() > TAMANHO_MAXIMO_DA_PLANILHA) {
            throw new ErroDeAplicacao(Erro.PLANILHA_GRANDE, arquivo.getSize() + " bytes");
        }
        List<List<String>> celulas = LeitorDePlanilha.ler(arquivo.getOriginalFilename(), arquivo.getBytes());
        Map<String, Unidade> cadastrados = new HashMap<>();
        cadastro.listarTodos(usuario.restaurante())
                .forEach(item -> cadastrados.put(ImportacaoDePlanilha.chaveDoNome(item.descricao()), item.unidade()));
        modelo.addAttribute("analise", AnaliseDePlanilha.analisar(celulas, cadastrados));
        modelo.addAttribute("nomeDoArquivo", arquivo.getOriginalFilename());
        modelo.addAttribute("menu", "itens");
        return "itens-planilha";
    }

    @PostMapping("/itens/planilha/confirmar")
    String importarPlanilha(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam String dados,
                            RedirectAttributes flash) {
        PlanilhaImportada importada = importacao.importar(usuario.restaurante(),
                AnaliseDePlanilha.lerConfirmacao(dados), usuario.nome());
        List<String> partes = new ArrayList<>();
        partes.add(importada.cadastrados().size() + " item(ns) novo(s) cadastrado(s)");
        if (importada.quantidadesLancadas() > 0) {
            partes.add(importada.quantidadesLancadas() + " quantidade(s) lançada(s) na contagem aberta");
        }
        flash.addFlashAttribute("sucesso", "Planilha importada: " + String.join(" e ", partes) + ".");
        if (!importada.avisos().isEmpty()) {
            flash.addFlashAttribute("avisos", importada.avisos());
        }
        return importada.quantidadesLancadas() > 0 ? "redirect:/contagem" : "redirect:/itens";
    }

    @GetMapping("/itens/{id}")
    String editar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id, Model modelo) {
        Item item = cadastro.listarTodos(usuario.restaurante()).stream()
                .filter(candidato -> candidato.id().valor().equals(id))
                .findFirst()
                .orElseThrow(() -> new ErroDeAplicacao(Erro.ITEM_NAO_ENCONTRADO, "item " + id));
        modelo.addAttribute("item", item);
        modelo.addAttribute("menu", "itens");
        return "item";
    }

    @PostMapping("/itens/{id}")
    String alterar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                   @RequestParam String descricao, @RequestParam(required = false) String categoria,
                   @RequestParam(required = false) String localEstoque,
                   @RequestParam(required = false) String consumoSemanal, RedirectAttributes flash) {
        cadastro.alterar(usuario.restaurante(), new ItemId(id), descricao, categoria, localEstoque,
                consumo(consumoSemanal));
        flash.addFlashAttribute("sucesso", "Item atualizado.");
        return "redirect:/itens";
    }

    @PostMapping("/itens/{id}/desativar")
    String desativar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                     RedirectAttributes flash) {
        cadastro.desativar(usuario.restaurante(), new ItemId(id));
        flash.addFlashAttribute("sucesso", "Item desativado. Ele some das contagens, mas o histórico fica.");
        return "redirect:/itens";
    }

    @PostMapping("/itens/{id}/reativar")
    String reativar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                    RedirectAttributes flash) {
        cadastro.reativar(usuario.restaurante(), new ItemId(id));
        flash.addFlashAttribute("sucesso", "Item reativado.");
        return "redirect:/itens";
    }

    /** Consumo em branco vale zero: o item entra no cadastro e nunca vira "a comprar" até ter consumo. */
    private static BigDecimal consumo(String digitado) {
        BigDecimal consumo = Numeros.decimal(digitado, Erro.NUMERO_INVALIDO);
        return consumo == null ? BigDecimal.ZERO : consumo;
    }
}
