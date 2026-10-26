package br.com.kvmsystem.orcamix.web.erro;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Todo erro vira uma mensagem em português com o que fazer e um código — nunca
 * um stacktrace. Erro de formulário do restaurante volta para a tela de onde
 * veio, com a mensagem em cima; erro de página aberta por link e erro em
 * página de leitura mostram a tela de erro.
 */
@ControllerAdvice
class ErrosDaWeb {

    private static final Logger LOG = LoggerFactory.getLogger(ErrosDaWeb.class);

    @ExceptionHandler(ErroDeAplicacao.class)
    ModelAndView erroDeAplicacao(ErroDeAplicacao erro, HttpServletRequest requisicao, HttpServletResponse resposta) {
        LOG.info("erro de aplicação {} em {} {}: {}", erro.codigo(), requisicao.getMethod(),
                CaminhoParaLog.de(requisicao), CaminhoParaLog.umaLinha(erro.getMessage()));
        MensagemDeErro mensagem = MensagemDeErro.de(erro);

        Optional<String> destino = destinoParaVoltar(requisicao);
        if ("POST".equals(requisicao.getMethod()) && destino.isPresent() && !paginaPorLink(requisicao)) {
            FlashMap flash = RequestContextUtils.getOutputFlashMap(requisicao);
            flash.put("erro", mensagem);
            if (requisicao.getHeader("HX-Request") != null) {
                // o htmx pede uma navegação inteira, e a mensagem chega pelo flash
                RequestContextUtils.getFlashMapManager(requisicao).saveOutputFlashMap(flash, requisicao, resposta);
                resposta.setHeader("HX-Redirect", destino.get());
                return new ModelAndView("fragmentos :: vazio");
            }
            return new ModelAndView("redirect:" + destino.get());
        }
        return telaDeErro(mensagem, StatusDosErros.de(erro.erro()), paginaPorLink(requisicao));
    }

    /** A única tela que envia arquivo é a de itens. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ModelAndView arquivoGrandeDemais(MaxUploadSizeExceededException excecao, HttpServletRequest requisicao) {
        LOG.info("arquivo grande demais em {} {}", requisicao.getMethod(), CaminhoParaLog.de(requisicao));
        RequestContextUtils.getOutputFlashMap(requisicao).put("erro",
                MensagemDeErro.de(new ErroDeAplicacao(Erro.PLANILHA_GRANDE, null)));
        return new ModelAndView("redirect:/itens");
    }

    /** Um endereço ou campo que não tem o formato esperado (um id que não é id, uma unidade que não existe). */
    @ExceptionHandler({TypeMismatchException.class, HttpMessageNotReadableException.class, MultipartException.class})
    ModelAndView formatoInvalido(Exception excecao, HttpServletRequest requisicao) {
        LOG.info("pedido com formato inválido em {} {}: {}", requisicao.getMethod(), CaminhoParaLog.de(requisicao),
                CaminhoParaLog.umaLinha(excecao.getMessage()));
        return telaDeErro(new MensagemDeErro("WEB-400", "Não foi possível entender este pedido.",
                "Volte para a tela inicial e tente de novo."), HttpStatus.BAD_REQUEST, paginaPorLink(requisicao));
    }

    @ExceptionHandler(Exception.class)
    ModelAndView inesperado(Exception excecao, HttpServletRequest requisicao) {
        if (excecao instanceof ErrorResponse resposta) {
            HttpStatusCode status = resposta.getStatusCode();
            int codigo = status.value();
            String texto = codigo == 404
                    ? "Esta página não existe."
                    : "Não foi possível atender este pedido.";
            return telaDeErro(new MensagemDeErro("WEB-" + codigo, texto,
                    "Volte para a tela inicial e tente de novo."), status, paginaPorLink(requisicao));
        }
        String id = UUID.randomUUID().toString().substring(0, 8);
        LOG.error("erro inesperado [{}] em {} {}", id, requisicao.getMethod(), CaminhoParaLog.de(requisicao), excecao);
        return telaDeErro(new MensagemDeErro("SIS-" + id, "Algo deu errado do nosso lado.",
                "Tente de novo em alguns instantes. Se continuar, avise o suporte informando este código."),
                HttpStatus.INTERNAL_SERVER_ERROR, paginaPorLink(requisicao));
    }

    static ModelAndView telaDeErro(MensagemDeErro mensagem, HttpStatusCode status, boolean publica) {
        Map<String, Object> modelo = new HashMap<>();
        modelo.put("erro", mensagem);
        modelo.put("publica", publica);
        // as telas de erro também mostram o menu a quem está logado
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (!publica && autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioDaSessao usuario) {
            modelo.put("usuario", usuario);
        }
        ModelAndView tela = new ModelAndView("erro", modelo);
        tela.setStatus(status);
        return tela;
    }

    private static boolean paginaPorLink(HttpServletRequest requisicao) {
        return CaminhoParaLog.paginaPorLink(requisicao);
    }

    /**
     * A tela de onde o formulário foi enviado, se vier do próprio site. Só o
     * caminho é aproveitado: nunca se redireciona para endereço de outro site.
     */
    private static Optional<String> destinoParaVoltar(HttpServletRequest requisicao) {
        String referer = requisicao.getHeader("Referer");
        if (referer == null || referer.isBlank()) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(referer);
            if (uri.getHost() == null || !uri.getHost().equalsIgnoreCase(requisicao.getServerName())) {
                return Optional.empty();
            }
            String caminho = uri.getRawPath();
            if (caminho == null || !caminho.startsWith("/") || caminho.startsWith("//")) {
                return Optional.empty();
            }
            return Optional.of(uri.getRawQuery() == null ? caminho : caminho + "?" + uri.getRawQuery());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
