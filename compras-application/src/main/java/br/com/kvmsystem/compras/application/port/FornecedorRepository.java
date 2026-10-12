package br.com.kvmsystem.compras.application.port;

import br.com.kvmsystem.compras.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;

import java.util.List;
import java.util.Optional;

/** Fornecedores cadastrados. Não existe delete: fornecedor sai de uso com {@code desativar()}. */
public interface FornecedorRepository {

    Optional<Fornecedor> findById(FornecedorId id);

    List<Fornecedor> findAll();

    List<Fornecedor> findByAtivoTrue();

    void save(Fornecedor fornecedor);
}
