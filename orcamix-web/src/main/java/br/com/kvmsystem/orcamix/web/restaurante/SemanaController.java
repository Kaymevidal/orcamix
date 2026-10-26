package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana;
import br.com.kvmsystem.orcamix.application.semana.IndicadoresDaSemana;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** A tela inicial: em que passo da semana o restaurante está, qual é o próximo e os números da compra em reais. */
@Controller
class SemanaController {

    private final AndamentoDaSemana andamento;
    private final IndicadoresDaSemana indicadores;
    private final CadastroDeItens itens;
    private final CadastroDeFornecedores fornecedores;
    private final CadastroDeFuncionarios funcionarios;

    SemanaController(AndamentoDaSemana andamento, IndicadoresDaSemana indicadores, CadastroDeItens itens,
                     CadastroDeFornecedores fornecedores, CadastroDeFuncionarios funcionarios) {
        this.andamento = andamento;
        this.indicadores = indicadores;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.funcionarios = funcionarios;
    }

    @GetMapping("/semana")
    String semana(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        IndicadoresDaSemana.Indicadores numeros = indicadores.calcular(restaurante);
        modelo.addAttribute("situacao", andamento.situacao(restaurante));
        modelo.addAttribute("quantidadeDeItens", itens.listarAtivos(restaurante).size());
        modelo.addAttribute("quantidadeDeFornecedores", fornecedores.listarAtivos(restaurante).size());
        modelo.addAttribute("quantidadeDeFuncionarios", funcionarios.listarAtivos(restaurante).size());
        modelo.addAttribute("ultimaCompra", numeros.ultimaCompra().orElse(null));
        modelo.addAttribute("economia", numeros.economia().orElse(null));
        modelo.addAttribute("estoque", numeros.estoque());
        modelo.addAttribute("dataDoEstoque", numeros.dataDoEstoque().orElse(null));
        modelo.addAttribute("menu", "semana");
        return "semana";
    }
}
