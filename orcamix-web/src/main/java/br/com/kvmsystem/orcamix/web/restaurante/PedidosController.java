package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.pedido.FechamentoDePedidos;
import br.com.kvmsystem.orcamix.application.pedido.PedidoParaEnviar;
import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoItem;
import br.com.kvmsystem.orcamix.domain.pedido.StatusPedido;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.UUID;

/**
 * O passo final da semana: um pedido por fornecedor. O restaurante confere a
 * mensagem, abre no WhatsApp e marca como enviado — aí os preços do pedido
 * entram no histórico.
 */
@Controller
class PedidosController {

    /** Um pedido com a mensagem pronta e os totais, que só o restaurante vê. */
    public record PedidoNaTela(PedidoParaEnviar mensagem, StatusPedido status, int quantidadeDeItens,
                               List<PedidoItem> itens) {

        public boolean rascunho() {
            return status == StatusPedido.RASCUNHO;
        }
    }

    private final FechamentoDePedidos fechamento;
    private final AndamentoDaSemana andamento;

    PedidosController(FechamentoDePedidos fechamento, AndamentoDaSemana andamento) {
        this.fechamento = fechamento;
        this.andamento = andamento;
    }

    @GetMapping("/pedidos")
    String pedidos(@AuthenticationPrincipal UsuarioDaSessao usuario, Model modelo) {
        EstabelecimentoId restaurante = usuario.restaurante();
        AndamentoDaSemana.Situacao situacao = andamento.situacao(restaurante);
        if (situacao.etapa() != AndamentoDaSemana.Etapa.PEDIDOS) {
            return "redirect:/semana";
        }
        List<Pedido> doRestaurante = fechamento.pedidosDaCotacao(restaurante, situacao.cotacao());
        List<PedidoNaTela> pedidos = doRestaurante.stream()
                .map(pedido -> new PedidoNaTela(fechamento.paraEnviar(restaurante, pedido.id()), pedido.status(),
                        pedido.itens().size(), pedido.itens()))
                .toList();
        modelo.addAttribute("pedidos", pedidos);
        modelo.addAttribute("totalGeral", pedidos.stream()
                .map(pedido -> pedido.mensagem().total())
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        modelo.addAttribute("menu", "pedidos");
        return "pedidos";
    }

    @PostMapping("/pedidos/{id}/enviado")
    String marcarEnviado(@AuthenticationPrincipal UsuarioDaSessao usuario, @PathVariable UUID id,
                         RedirectAttributes flash) {
        fechamento.marcarEnviado(usuario.restaurante(), new PedidoId(id));
        flash.addFlashAttribute("sucesso", "Pedido marcado como enviado. Os preços entraram no histórico.");
        return "redirect:/pedidos";
    }
}
