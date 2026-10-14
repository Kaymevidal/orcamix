package br.com.kvmsystem.orcamix.web.publico;

import br.com.kvmsystem.orcamix.application.contagem.ListaParaContar;
import br.com.kvmsystem.orcamix.application.contagem.PaginaDeContagem;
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

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A página que o funcionário abre pelo link do WhatsApp, sem login: conta os
 * itens da lista dele e envia — uma vez só. Depois do envio o link fecha, e a
 * página só agradece: ele não volta a ver os itens nem o que digitou.
 */
@Controller
class LinkContagemController {

    private static final String PREFIXO_DO_CAMPO = "q_";

    private final PaginaDeContagem pagina;

    LinkContagemController(PaginaDeContagem pagina) {
        this.pagina = pagina;
    }

    @GetMapping("/l/{token}")
    String abrir(@PathVariable String token, Model modelo) {
        ListaParaContar lista = pagina.abrir(token);
        modelo.addAttribute("lista", lista);
        modelo.addAttribute("token", token);
        modelo.addAttribute("digitado", Map.of());
        return "link-contagem";
    }

    @PostMapping("/l/{token}")
    String enviar(@PathVariable String token, @RequestParam Map<String, String> campos, Model modelo,
                  HttpServletResponse resposta) {
        try {
            Map<ItemId, BigDecimal> quantidades = new LinkedHashMap<>();
            for (Map.Entry<String, String> campo : campos.entrySet()) {
                if (campo.getKey().startsWith(PREFIXO_DO_CAMPO)) {
                    ItemId item = new ItemId(idDoCampo(campo.getKey()));
                    quantidades.put(item, Numeros.decimal(campo.getValue(), Erro.QUANTIDADE_INVALIDA));
                }
            }
            pagina.enviar(token, quantidades);
        } catch (ErroDeAplicacao erro) {
            if (erro.erro() == Erro.LINK_INVALIDO) {
                throw erro;
            }
            // volta para a mesma página com o que ele digitou, para não perder a contagem
            resposta.setStatus(StatusDosErros.de(erro.erro()).value());
            modelo.addAttribute("lista", pagina.abrir(token));
            modelo.addAttribute("token", token);
            modelo.addAttribute("digitado", campos);
            modelo.addAttribute("erro", MensagemDeErro.de(erro));
            return "link-contagem";
        }
        return "redirect:/l/" + token;
    }

    private static UUID idDoCampo(String nomeDoCampo) {
        try {
            return UUID.fromString(nomeDoCampo.substring(PREFIXO_DO_CAMPO.length()));
        } catch (IllegalArgumentException e) {
            throw new ErroDeAplicacao(Erro.DADOS_INVALIDOS, "campo inválido: " + nomeDoCampo, e);
        }
    }
}
