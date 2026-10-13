package br.com.kvmsystem.orcamix.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** Tipos do Java que o JDBC não entrega direto: instantes em {@code timestamptz}. */
final class Colunas {

    private Colunas() {
    }

    static OffsetDateTime paraBanco(Instant instante) {
        return instante == null ? null : instante.atOffset(ZoneOffset.UTC);
    }

    static Instant instante(ResultSet resultado, String coluna) throws SQLException {
        OffsetDateTime valor = resultado.getObject(coluna, OffsetDateTime.class);
        return valor == null ? null : valor.toInstant();
    }

    static UUID uuid(ResultSet resultado, String coluna) throws SQLException {
        return resultado.getObject(coluna, UUID.class);
    }

    static LocalDate data(ResultSet resultado, String coluna) throws SQLException {
        return resultado.getObject(coluna, LocalDate.class);
    }

    /**
     * O {@code upsert} protegido por restaurante devolve zero linhas quando a
     * linha existe e é de outro restaurante. Isso nunca acontece pelo produto —
     * os ids vêm de leituras já filtradas —, então é bug, e não sobrescrita.
     */
    static void exigirDono(int linhasGravadas, String tabela, Object id) {
        if (linhasGravadas == 0) {
            throw new IllegalStateException(
                    "tentativa de gravar por cima de dado de outro restaurante: " + tabela + " " + id);
        }
    }
}
