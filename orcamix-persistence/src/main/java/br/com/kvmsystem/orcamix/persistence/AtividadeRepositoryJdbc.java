package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.AtividadeRepository;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.AtividadeId;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAutor;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Set;

/** Só inclui e lê: a tabela recusa UPDATE e DELETE (V2). */
public final class AtividadeRepositoryJdbc implements AtividadeRepository {

    private static final RowMapper<Atividade> ATIVIDADE = (resultado, linha) -> new Atividade(
            new AtividadeId(Colunas.uuid(resultado, "id")),
            Colunas.instante(resultado, "ocorrida_em"),
            new Autor(TipoDeAutor.valueOf(resultado.getString("autor_tipo")), Colunas.uuid(resultado, "autor_id"),
                    resultado.getString("autor_nome")),
            TipoDeAtividade.valueOf(resultado.getString("tipo")),
            resultado.getString("detalhe"));

    private final JdbcClient jdbc;

    public AtividadeRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(EstabelecimentoId estabelecimento, Atividade atividade) {
        jdbc.sql("""
                        insert into atividade (id, estabelecimento_id, ocorrida_em, tipo, autor_tipo, autor_id,
                                               autor_nome, detalhe)
                        values (:id, :estabelecimento, :quando, :tipo, :autorTipo, :autorId, :autorNome, :detalhe)
                        """)
                .param("id", atividade.id().valor())
                .param("estabelecimento", estabelecimento.valor())
                .param("quando", Colunas.paraBanco(atividade.quando()))
                .param("tipo", atividade.tipo().name())
                .param("autorTipo", atividade.autor().tipo().name())
                .param("autorId", atividade.autor().id())
                .param("autorNome", atividade.autor().nome())
                .param("detalhe", atividade.detalhe())
                .update();
    }

    /** No mesmo instante, a que foi gravada por último vem primeiro. */
    @Override
    public List<Atividade> findRecentes(EstabelecimentoId estabelecimento, Set<TipoDeAtividade> tipos, int limite,
                                        int deslocamento) {
        String filtroDeTipo = tipos.isEmpty() ? "" : "and tipo in (:tipos)";
        var consulta = jdbc.sql("""
                        select id, ocorrida_em, tipo, autor_tipo, autor_id, autor_nome, detalhe
                        from atividade
                        where estabelecimento_id = :estabelecimento
                        %s
                        order by ocorrida_em desc, ordem desc
                        limit :limite offset :deslocamento
                        """.formatted(filtroDeTipo))
                .param("estabelecimento", estabelecimento.valor())
                .param("limite", limite)
                .param("deslocamento", deslocamento);
        if (!tipos.isEmpty()) {
            consulta = consulta.param("tipos", tipos.stream().map(Enum::name).toList());
        }
        return consulta.query(ATIVIDADE).list();
    }
}
