package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.auditoria.TrilhaDeAuditoria;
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

/** A tela inicial: em que passo da semana o restaurante está, qual é o próximo e o que mudou por último. */
@Controller
class SemanaController {

    private final AndamentoDaSemana andamento;
    private final CadastroDeItens itens;
    private final CadastroDeFornecedores fornecedores;
    private final CadastroDeFuncionarios funcionarios;

    private final TrilhaDeAuditoria trilha;

    SemanaController(AndamentoDaSemana andamento, CadastroDeItens itens, CadastroDeFornecedores fornecedores,
                     CadastroDeFuncionarios funcionarios, TrilhaDeAuditoria trilha) {
        this.andamento = andamento;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.funcionarios = funcionarios;
        this.trilha = trilha;
    }

    @GetMapping("/semana")
    String semana(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        modelo.addAttribute("situacao", andamento.situacao(restaurante));
        modelo.addAttribute("quantidadeDeItens", itens.listarAtivos(restaurante).size());
        modelo.addAttribute("quantidadeDeFornecedores", fornecedores.listarAtivos(restaurante).size());
        modelo.addAttribute("quantidadeDeFuncionarios", funcionarios.listarAtivos(restaurante).size());
        modelo.addAttribute("atividadesRecentes", trilha.recentes(restaurante, 6));
        modelo.addAttribute("menu", "semana");
        return "semana";
    }
}
