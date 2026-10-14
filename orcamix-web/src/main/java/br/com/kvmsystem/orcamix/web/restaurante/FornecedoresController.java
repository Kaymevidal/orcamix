package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.web.apresentacao.Numeros;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cadastro dos fornecedores e de quais itens cada um vende — é o que define
 * quem recebe quais itens na cotação. Fornecedor nunca é apagado: só desativado.
 */
@Controller
class FornecedoresController {

    /** Uma linha da tela do fornecedor: o item e, se o fornecedor o vende, o vínculo. */
    public record ItemDoFornecedor(Item item, FornecedorItem vinculo) {

        public boolean vende() {
            return vinculo != null;
        }
    }

    private final CadastroDeFornecedores fornecedores;
    private final CadastroDeItens itens;

    FornecedoresController(CadastroDeFornecedores fornecedores, CadastroDeItens itens) {
        this.fornecedores = fornecedores;
        this.itens = itens;
    }

    @GetMapping("/fornecedores")
    String listar(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        List<Fornecedor> todos = fornecedores.listarTodos(usuario.restaurante());
        modelo.addAttribute("ativos", todos.stream().filter(Fornecedor::ativo).toList());
        modelo.addAttribute("desativados", todos.stream().filter(fornecedor -> !fornecedor.ativo()).toList());
        modelo.addAttribute("menu", "fornecedores");
        return "fornecedores";
    }

    @PostMapping("/fornecedores")
    String cadastrar(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam String nome,
                     @RequestParam String telefone, @RequestParam(required = false) String email,
                     @RequestParam(required = false) String observacoes, RedirectAttributes flash) {
        FornecedorId id = fornecedores.cadastrar(usuario.restaurante(), nome, telefone, email, observacoes);
        flash.addFlashAttribute("sucesso",
                "Fornecedor cadastrado. Agora diga quais itens ele vende.");
        return "redirect:/fornecedores/" + id.valor();
    }

    @GetMapping("/fornecedores/{id}")
    String detalhe(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id, Model modelo) {
        Fornecedor fornecedor = fornecedores.listarTodos(usuario.restaurante()).stream()
                .filter(candidato -> candidato.id().valor().equals(id))
                .findFirst()
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FORNECEDOR_NAO_ENCONTRADO, "fornecedor " + id));
        Map<ItemId, FornecedorItem> vinculos = fornecedores
                .itensDoFornecedor(usuario.restaurante(), fornecedor.id()).stream()
                .collect(Collectors.toMap(FornecedorItem::item, Function.identity()));
        List<ItemDoFornecedor> linhas = itens.listarAtivos(usuario.restaurante()).stream()
                .map(item -> new ItemDoFornecedor(item, vinculos.get(item.id())))
                .toList();
        modelo.addAttribute("fornecedor", fornecedor);
        modelo.addAttribute("linhas", linhas);
        modelo.addAttribute("menu", "fornecedores");
        return "fornecedor";
    }

    @PostMapping("/fornecedores/{id}")
    String alterar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                   @RequestParam String nome, @RequestParam String telefone,
                   @RequestParam(required = false) String email,
                   @RequestParam(required = false) String observacoes, RedirectAttributes flash) {
        fornecedores.alterar(usuario.restaurante(), new FornecedorId(id), nome, telefone, email, observacoes);
        flash.addFlashAttribute("sucesso", "Fornecedor atualizado.");
        return "redirect:/fornecedores/" + id;
    }

    @PostMapping("/fornecedores/{id}/desativar")
    String desativar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                     RedirectAttributes flash) {
        fornecedores.desativar(usuario.restaurante(), new FornecedorId(id));
        flash.addFlashAttribute("sucesso", "Fornecedor desativado. Ele não recebe mais cotações, mas o histórico fica.");
        return "redirect:/fornecedores";
    }

    @PostMapping("/fornecedores/{id}/reativar")
    String reativar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                    RedirectAttributes flash) {
        fornecedores.reativar(usuario.restaurante(), new FornecedorId(id));
        flash.addFlashAttribute("sucesso", "Fornecedor reativado.");
        return "redirect:/fornecedores";
    }

    /** O fornecedor passa a vender o item, ou o vínculo existente é atualizado. */
    @PostMapping("/fornecedores/{id}/itens/{item}")
    String vincular(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                    @PathVariable UUID item, @RequestParam(required = false) String codigo,
                    @RequestParam(required = false) String embalagem, RedirectAttributes flash) {
        BigDecimal embalagemMinima = Numeros.decimal(embalagem, Erro.DADOS_INVALIDOS);
        fornecedores.vincularItem(usuario.restaurante(), new FornecedorId(id), new ItemId(item), codigo,
                embalagemMinima == null ? BigDecimal.ONE : embalagemMinima);
        flash.addFlashAttribute("sucesso", "Item salvo para este fornecedor.");
        return "redirect:/fornecedores/" + id;
    }

    @PostMapping("/fornecedores/{id}/itens/{item}/remover")
    String desvincular(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                       @PathVariable UUID item, RedirectAttributes flash) {
        fornecedores.desvincularItem(usuario.restaurante(), new FornecedorId(id), new ItemId(item));
        flash.addFlashAttribute("sucesso", "Item retirado deste fornecedor.");
        return "redirect:/fornecedores/" + id;
    }
}
