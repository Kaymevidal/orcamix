package br.com.kvmsystem.orcamix.web.restaurante;

import br.com.kvmsystem.orcamix.application.auditoria.TrilhaDeAuditoria;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.CategoriaDeAtividade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.web.apresentacao.Csv;
import br.com.kvmsystem.orcamix.web.apresentacao.Formatos;
import br.com.kvmsystem.orcamix.web.seguranca.UsuarioDaSessao;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

/**
 * A trilha de auditoria do restaurante: quem fez o quê e quando, com filtro
 * por área e planilha para baixar. Só leitura — nada aqui muda a trilha.
 */
@Controller
class HistoricoController {

    private final TrilhaDeAuditoria trilha;
    private final EstabelecimentoRepository estabelecimentos;
    private final Formatos formatos;

    HistoricoController(TrilhaDeAuditoria trilha, EstabelecimentoRepository estabelecimentos, Formatos formatos) {
        this.trilha = trilha;
        this.estabelecimentos = estabelecimentos;
        this.formatos = formatos;
    }

    @GetMapping("/historico")
    String listar(@AuthenticationPrincipal UsuarioDaSessao usuario,
                  @RequestParam(required = false) String categoria,
                  @RequestParam(required = false) String pagina, Model modelo) {
        CategoriaDeAtividade filtro = categoria(categoria);
        modelo.addAttribute("trilha", trilha.listar(usuario.restaurante(), filtro, numero(pagina)));
        modelo.addAttribute("categorias", CategoriaDeAtividade.values());
        modelo.addAttribute("categoria", filtro);
        modelo.addAttribute("menu", "historico");
        return "historico";
    }

    @GetMapping("/historico.csv")
    ResponseEntity<byte[]> baixar(@AuthenticationPrincipal UsuarioDaSessao usuario,
                                  @RequestParam(required = false) String categoria) {
        ZoneId fuso = estabelecimentos.findById(usuario.restaurante()).map(Estabelecimento::fuso)
                .orElse(ZoneId.of("America/Sao_Paulo"));
        StringBuilder planilha = new StringBuilder(Csv.BOM)
                .append(Csv.linha(List.of("Data e hora", "Quem", "Papel", "Área", "Ação", "Detalhe")));
        for (Atividade atividade : trilha.exportar(usuario.restaurante(), categoria(categoria))) {
            planilha.append(Csv.linha(List.of(
                    formatos.momento(atividade.quando(), fuso),
                    atividade.autor().nome(),
                    atividade.autor().tipo().descricao(),
                    atividade.tipo().categoria().descricao(),
                    atividade.tipo().descricao(),
                    atividade.detalhe())));
        }
        String arquivo = "historico-orcamix-" + LocalDate.now(fuso) + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(arquivo).build()
                        .toString())
                .body(planilha.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Filtro que não existe vira "todas", em vez de erro: é só um link de filtro. */
    private static CategoriaDeAtividade categoria(String nome) {
        return Arrays.stream(CategoriaDeAtividade.values())
                .filter(categoria -> categoria.name().equals(nome))
                .findFirst()
                .orElse(null);
    }

    private static int numero(String pagina) {
        try {
            return pagina == null ? 1 : Integer.parseInt(pagina.strip());
        } catch (NumberFormatException invalida) {
            return 1;
        }
    }
}
