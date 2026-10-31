package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedor;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;

import java.util.List;
import java.util.Optional;

/**
 * Contas de fornecedor na plataforma. Diferente de {@link FornecedorRepository},
 * que guarda a agenda de fornecedores de um restaurante: aqui o fornecedor é
 * raiz própria e não pertence a nenhum {@code estabelecimento_id}.
 *
 * <p>Não existe delete: conta sai de uso com {@code desativar()}.
 */
public interface ContaDeFornecedorRepository {

    Optional<ContaDeFornecedor> findById(ContaDeFornecedorId id);

    /** O e-mail é único na plataforma inteira: é por ele que o fornecedor entra. */
    Optional<ContaDeFornecedor> findByEmail(String email);

    Optional<ContaDeFornecedor> findByCnpj(String cnpj);

    /**
     * As contas ativas que entregam nesta cidade — o que o restaurante vê na
     * vitrine. Fornecedor desativado nunca aparece.
     */
    List<ContaDeFornecedor> findAtivosQueAtendem(Cidade cidade);

    List<ContaDeFornecedor> findAll();

    void save(ContaDeFornecedor conta);
}
