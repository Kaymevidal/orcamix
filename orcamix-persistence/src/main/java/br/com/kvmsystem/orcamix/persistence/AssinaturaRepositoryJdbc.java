package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.pagamento.Assinatura;
import br.com.kvmsystem.orcamix.application.pagamento.Plano;
import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import br.com.kvmsystem.orcamix.application.port.AssinaturaRepository;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.Optional;

public final class AssinaturaRepositoryJdbc implements AssinaturaRepository {

    private final JdbcClient jdbc;

    public AssinaturaRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(Assinatura assinatura) {
        jdbc.sql("""
                        insert into assinatura
                            (estabelecimento_id, plano, status, valor, id_externo, criado_em, atualizado_em)
                        values
                            (:estabelecimento, :plano, :status, :valor, :idExterno, :criadoEm, :atualizadoEm)
                        on conflict (estabelecimento_id) do update set
                            plano = excluded.plano,
                            status = excluded.status,
                            valor = excluded.valor,
                            id_externo = excluded.id_externo,
                            atualizado_em = excluded.atualizado_em
                        """)
                .param("estabelecimento", assinatura.estabelecimento().valor())
                .param("plano", assinatura.plano().name())
                .param("status", assinatura.status().name())
                .param("valor", assinatura.valor())
                .param("idExterno", assinatura.idExterno())
                .param("criadoEm", Colunas.paraBanco(assinatura.criadoEm()))
                .param("atualizadoEm", Colunas.paraBanco(assinatura.atualizadoEm()))
                .update();
    }

    @Override
    public Optional<Assinatura> findByEstabelecimento(EstabelecimentoId estabelecimento) {
        return jdbc.sql("""
                        select estabelecimento_id, plano, status, valor, id_externo, criado_em, atualizado_em
                        from assinatura where estabelecimento_id = :id
                        """)
                .param("id", estabelecimento.valor())
                .query(this::mapear)
                .optional();
    }

    @Override
    public Optional<Assinatura> findByIdExterno(String idExterno) {
        return jdbc.sql("""
                        select estabelecimento_id, plano, status, valor, id_externo, criado_em, atualizado_em
                        from assinatura where id_externo = :id
                        """)
                .param("id", idExterno)
                .query(this::mapear)
                .optional();
    }

    @Override
    public long contarComStatus(StatusDaAssinatura status) {
        return jdbc.sql("select count(*) from assinatura where status = :status")
                .param("status", status.name())
                .query(Long.class)
                .single();
    }

    private Assinatura mapear(java.sql.ResultSet resultado, int linha) throws java.sql.SQLException {
        return new Assinatura(
                new EstabelecimentoId(Colunas.uuid(resultado, "estabelecimento_id")),
                Plano.valueOf(resultado.getString("plano")),
                StatusDaAssinatura.valueOf(resultado.getString("status")),
                resultado.getBigDecimal("valor"),
                resultado.getString("id_externo"),
                Colunas.instante(resultado, "criado_em"),
                Colunas.instante(resultado, "atualizado_em"));
    }
}
