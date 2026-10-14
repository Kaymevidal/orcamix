package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** A tela inicial: em que passo da semana o restaurante está e qual é o próximo. */
@Controller
class SemanaController {

    private final AndamentoDaSemana andamento;
    private final CadastroDeItens itens;
    private final CadastroDeFornecedores fornecedores;
    private final CadastroDeFuncionarios funcionarios;

    SemanaController(AndamentoDaSemana andamento, CadastroDeItens itens, CadastroDeFornecedores fornecedores,
                     CadastroDeFuncionarios funcionarios) {
        this.andamento = andamento;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.funcionarios = funcionarios;
    }

    @GetMapping("/semana")
    String semana(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        modelo.addAttribute("situacao", andamento.situacao(restaurante));
        modelo.addAttribute("quantidadeDeItens", itens.listarAtivos(restaurante).size());
        modelo.addAttribute("quantidadeDeFornecedores", fornecedores.listarAtivos(restaurante).size());
        modelo.addAttribute("quantidadeDeFuncionarios", funcionarios.listarAtivos(restaurante).size());
        modelo.addAttribute("menu", "semana");
        return "semana";
    }
}
