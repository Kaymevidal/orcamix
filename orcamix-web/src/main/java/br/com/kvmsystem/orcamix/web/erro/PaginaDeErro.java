package br.com.kvmsystem.orcamix.web.erro;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.WebAttributes;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import java.util.UUID;

/**
 * O que não passa pelo {@link ErrosDaWeb} — erro barrado antes de chegar a um
 * controller (CSRF vencido, endereço recusado pelo firewall, página que não
 * existe) — também vira a tela de erro em português, nunca a página padrão do
 * Spring.
 */
@Controller
class PaginaDeErro implements ErrorController {

    private static final Logger LOG = LoggerFactory.getLogger(PaginaDeErro.class);
    private static final String VOLTE = "Volte para a tela inicial e tente de novo.";

    @RequestMapping("/error")
    ModelAndView erro(HttpServletRequest requisicao) {
        HttpStatus status = status(requisicao);
        String caminho = caminhoOriginal(requisicao);
        boolean publica = caminho.startsWith("/l/") || caminho.startsWith("/c/");
        return ErrosDaWeb.telaDeErro(mensagem(requisicao, status, caminho), status, publica);
    }

    private static MensagemDeErro mensagem(HttpServletRequest requisicao, HttpStatus status, String caminho) {
        return switch (status) {
            case NOT_FOUND -> new MensagemDeErro("WEB-404", "Esta página não existe.",
                    "Confira o endereço ou volte para a tela inicial.");
            case FORBIDDEN -> requisicao.getAttribute(WebAttributes.ACCESS_DENIED_403) instanceof CsrfException
                    ? new MensagemDeErro("WEB-403", "A página ficou aberta tempo demais.",
                            "Volte, atualize a página e faça de novo.")
                    : new MensagemDeErro("WEB-403", "Você não tem acesso a esta página.", VOLTE);
            case BAD_REQUEST -> new MensagemDeErro("WEB-400", "Não foi possível entender este pedido.", VOLTE);
            case INTERNAL_SERVER_ERROR -> {
                String id = UUID.randomUUID().toString().substring(0, 8);
                Object excecao = requisicao.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
                LOG.error("erro inesperado [{}] fora dos controllers em {}", id, CaminhoParaLog.semSegredo(caminho),
                        excecao instanceof Throwable t ? t : null);
                yield new MensagemDeErro("SIS-" + id, "Algo deu errado do nosso lado.",
                        "Tente de novo em alguns instantes. Se continuar, avise o suporte informando este código.");
            }
            default -> new MensagemDeErro("WEB-" + status.value(), "Não foi possível atender este pedido.", VOLTE);
        };
    }

    private static HttpStatus status(HttpServletRequest requisicao) {
        Object codigo = requisicao.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        HttpStatus status = codigo instanceof Integer numero ? HttpStatus.resolve(numero) : null;
        return status == null || status.is2xxSuccessful() ? HttpStatus.INTERNAL_SERVER_ERROR : status;
    }

    private static String caminhoOriginal(HttpServletRequest requisicao) {
        Object uri = requisicao.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String caminho = uri instanceof String texto ? texto : "";
        String contexto = requisicao.getContextPath();
        return contexto != null && !contexto.isEmpty() && caminho.startsWith(contexto)
                ? caminho.substring(contexto.length())
                : caminho;
    }
}
