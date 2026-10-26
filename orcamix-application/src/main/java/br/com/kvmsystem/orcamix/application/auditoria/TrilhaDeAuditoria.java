package br.com.kvmsystem.orcamix.application.auditoria;

import br.com.kvmsystem.orcamix.application.port.AtividadeRepository;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.CategoriaDeAtividade;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;

import java.util.List;
import java.util.Set;

/** A leitura da trilha: quem fez o quê e quando, no restaurante, da mais recente para a mais antiga. */
public final class TrilhaDeAuditoria {

    public static final int TAMANHO_DA_PAGINA = 50;
    /** Ninguém lê 500 mil linhas pela tela; o limite evita uma consulta cara com deslocamento gigante. */
    static final int ULTIMA_PAGINA = 10_000;
    /** Um ano de uso intenso cabe; a planilha continua abrindo no Excel. */
    public static final int LIMITE_DA_EXPORTACAO = 20_000;

    private final AtividadeRepository atividades;
    private final RegistroDeAtividades registro;

    public TrilhaDeAuditoria(AtividadeRepository atividades, RegistroDeAtividades registro) {
        this.atividades = atividades;
        this.registro = registro;
    }

    /**
     * @param categoria {@code null} = todas
     * @param pagina    a partir de 1; fora da faixa vira a mais próxima
     */
    public PaginaDaTrilha listar(EstabelecimentoId estabelecimento, CategoriaDeAtividade categoria, int pagina) {
        int atual = Math.clamp(pagina, 1, ULTIMA_PAGINA);
        List<Atividade> lidas = atividades.findRecentes(estabelecimento, tipos(categoria), TAMANHO_DA_PAGINA + 1,
                (atual - 1) * TAMANHO_DA_PAGINA);
        boolean temProxima = lidas.size() > TAMANHO_DA_PAGINA && atual < ULTIMA_PAGINA;
        return new PaginaDaTrilha(lidas.subList(0, Math.min(lidas.size(), TAMANHO_DA_PAGINA)), atual, atual > 1,
                temProxima);
    }

    /** As últimas registradas, da mais recente para a mais antiga. */
    public List<Atividade> recentes(EstabelecimentoId estabelecimento, int quantas) {
        return atividades.findRecentes(estabelecimento, Set.of(), Math.clamp(quantas, 1, TAMANHO_DA_PAGINA), 0);
    }

    /**
     * Para baixar em planilha: as mais recentes primeiro, até {@link #LIMITE_DA_EXPORTACAO}. Baixar a
     * trilha também fica na trilha — os dados saíram do sistema, e o responsável precisa saber quem levou.
     *
     * @param categoria {@code null} = todas
     */
    public List<Atividade> exportar(EstabelecimentoId estabelecimento, CategoriaDeAtividade categoria) {
        List<Atividade> exportadas = atividades.findRecentes(estabelecimento, tipos(categoria),
                LIMITE_DA_EXPORTACAO, 0);
        registro.peloUsuario(estabelecimento, TipoDeAtividade.HISTORICO_EXPORTADO,
                Detalhe.contagem(exportadas.size(), "atividade", "atividades")
                        + (categoria == null ? ", todas as áreas" : ", área " + categoria.descricao()));
        return exportadas;
    }

    private static Set<TipoDeAtividade> tipos(CategoriaDeAtividade categoria) {
        return categoria == null ? Set.of() : TipoDeAtividade.da(categoria);
    }

    public record PaginaDaTrilha(List<Atividade> atividades, int pagina, boolean temAnterior, boolean temProxima) {

        public PaginaDaTrilha {
            atividades = List.copyOf(atividades);
        }
    }
}
