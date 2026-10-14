package br.com.kvmsystem.orcamix.domain.auditoria;

import br.com.kvmsystem.orcamix.domain.Validacoes;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;

import java.util.Objects;
import java.util.UUID;

/**
 * Quem fez. O nome é o do momento: se a pessoa mudar de nome depois, o
 * registro antigo continua dizendo quem era na época. Sem telefone nem e-mail.
 */
public record Autor(TipoDeAutor tipo, UUID id, String nome) {

    public Autor {
        Objects.requireNonNull(tipo, "tipo do autor é obrigatório");
        Objects.requireNonNull(id, "id do autor é obrigatório");
        nome = Validacoes.exigirTexto(nome, "nome do autor");
    }

    public static Autor usuario(UsuarioId id, String nome) {
        return new Autor(TipoDeAutor.USUARIO, id.valor(), nome);
    }

    public static Autor funcionario(FuncionarioId id, String nome) {
        return new Autor(TipoDeAutor.FUNCIONARIO, id.valor(), nome);
    }

    public static Autor fornecedor(FornecedorId id, String nome) {
        return new Autor(TipoDeAutor.FORNECEDOR, id.valor(), nome);
    }
}
