package br.com.kvmsystem.orcamix.domain.plataforma;

import java.util.Objects;
import java.util.UUID;

/**
 * Identidade da conta de fornecedor na plataforma.
 *
 * <p>Não se confunde com {@code FornecedorId}, que identifica o fornecedor na
 * agenda de um restaurante. Um restaurante pode ter fornecedor que nunca entrou
 * no OrçaFood, e um fornecedor cadastrado atende vários restaurantes: são
 * coisas diferentes, com identidades diferentes.
 */
public record ContaDeFornecedorId(UUID valor) {

    public ContaDeFornecedorId {
        Objects.requireNonNull(valor, "valor do ContaDeFornecedorId é obrigatório");
    }

    public static ContaDeFornecedorId novo() {
        return new ContaDeFornecedorId(UUID.randomUUID());
    }

    public static ContaDeFornecedorId de(String valor) {
        return new ContaDeFornecedorId(UUID.fromString(valor));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
