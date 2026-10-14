package br.com.kvmsystem.orcamix.web.publico;

import br.com.kvmsystem.orcamix.application.cotacao.CotacaoParaResponder;
import br.com.kvmsystem.orcamix.application.cotacao.PaginaDeCotacao;
import br.com.kvmsystem.orcamix.application.cotacao.PrecoInformado;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.web.apresentacao.Numeros;
import br.com.kvmsystem.orcamix.web.erro.MensagemDeErro;
import br.com.kvmsystem.orcamix.web.erro.StatusDosErros;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A página que o fornecedor abre pelo link do WhatsApp, sem cadastro e sem
 * login: vê só os itens dele, preenche o preço (ou marca "não tenho") e envia.
 * Pode corrigir e enviar de novo até o prazo. Não há total, estoque nem preço
 * de outro fornecedor nesta página — o tipo {@link CotacaoParaResponder} não
 * tem campo para isso.
 */
@Controller
class LinkCotacaoController {

    private final PaginaDeCotacao pagina;

    LinkCotacaoController(PaginaDeCotacao pagina) {
        this.pagina = pagina;
    }

    @GetMapping("/c/{token}")
    String abrir(@PathVariable String token, @RequestParam(required = false) String enviado, Model modelo) {
        modelo.addAttribute("cotacao", pagina.abrir(token));
        modelo.addAttribute("token", token);
        modelo.addAttribute("enviado", enviado != null);
        modelo.addAttribute("digitado", Map.of());
        return "link-cotacao";
    }

    @PostMapping("/c/{token}")
    String responder(@PathVariable String token, @RequestParam Map<String, String> campos, Model modelo,
                     HttpServletResponse resposta) {
        CotacaoParaResponder atual = pagina.abrir(token);
        try {
            List<PrecoInformado> precos = new ArrayList<>();
            for (CotacaoParaResponder.ItemParaCotar item : atual.itens()) {
                String id = item.item().valor().toString();
                precos.add(new PrecoInformado(
                        new ItemId(item.item().valor()),
                        Numeros.decimal(campos.get("preco_" + id), Erro.PRECO_INVALIDO),
                        campos.containsKey("naotenho_" + id),
                        campos.get("obs_" + id)));
            }
            pagina.responder(token, precos);
        } catch (ErroDeAplicacao erro) {
            // volta para a mesma página com o que ele digitou, para não perder o preenchimento
            resposta.setStatus(StatusDosErros.de(erro.erro()).value());
            modelo.addAttribute("cotacao", atual);
            modelo.addAttribute("token", token);
            modelo.addAttribute("enviado", false);
            modelo.addAttribute("digitado", campos);
            modelo.addAttribute("erro", MensagemDeErro.de(erro));
            return "link-cotacao";
        }
        return "redirect:/c/" + token + "?enviado";
    }
}
