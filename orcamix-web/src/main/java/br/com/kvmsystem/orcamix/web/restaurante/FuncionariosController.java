package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.UUID;

/**
 * Cadastro dos funcionários que recebem lista de contagem pelo WhatsApp. Eles
 * não têm login: entram pelo link. O telefone serve para o WhatsApp e mais nada.
 */
@Controller
class FuncionariosController {

    private final CadastroDeFuncionarios cadastro;

    FuncionariosController(CadastroDeFuncionarios cadastro) {
        this.cadastro = cadastro;
    }

    @GetMapping("/funcionarios")
    String listar(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        List<Funcionario> todos = cadastro.listarTodos(usuario.restaurante());
        modelo.addAttribute("ativos", todos.stream().filter(Funcionario::ativo).toList());
        modelo.addAttribute("desativados", todos.stream().filter(funcionario -> !funcionario.ativo()).toList());
        modelo.addAttribute("menu", "funcionarios");
        return "funcionarios";
    }

    @PostMapping("/funcionarios")
    String cadastrar(@AuthenticationPrincipal UsuarioDaSessao usuario, @RequestParam String nome,
                     @RequestParam String telefone, RedirectAttributes flash) {
        cadastro.cadastrar(usuario.restaurante(), nome, telefone);
        flash.addFlashAttribute("sucesso", "Funcionário cadastrado: " + nome.strip() + ".");
        return "redirect:/funcionarios";
    }

    @GetMapping("/funcionarios/{id}")
    String editar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id, Model modelo) {
        Funcionario funcionario = cadastro.listarTodos(usuario.restaurante()).stream()
                .filter(candidato -> candidato.id().valor().equals(id))
                .findFirst()
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FUNCIONARIO_NAO_ENCONTRADO, "funcionário " + id));
        modelo.addAttribute("funcionario", funcionario);
        modelo.addAttribute("menu", "funcionarios");
        return "funcionario";
    }

    @PostMapping("/funcionarios/{id}")
    String alterar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                   @RequestParam String nome, @RequestParam String telefone, RedirectAttributes flash) {
        cadastro.alterar(usuario.restaurante(), new FuncionarioId(id), nome, telefone);
        flash.addFlashAttribute("sucesso", "Funcionário atualizado.");
        return "redirect:/funcionarios";
    }

    @PostMapping("/funcionarios/{id}/desativar")
    String desativar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                     RedirectAttributes flash) {
        cadastro.desativar(usuario.restaurante(), new FuncionarioId(id));
        flash.addFlashAttribute("sucesso", "Funcionário desativado.");
        return "redirect:/funcionarios";
    }

    @PostMapping("/funcionarios/{id}/reativar")
    String reativar(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                    RedirectAttributes flash) {
        cadastro.reativar(usuario.restaurante(), new FuncionarioId(id));
        flash.addFlashAttribute("sucesso", "Funcionário reativado.");
        return "redirect:/funcionarios";
    }
}
