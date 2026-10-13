package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;

import java.util.List;
import java.util.Optional;

/** Fornecedores cadastrados. Não existe delete: fornecedor sai de uso com {@code desativar()}. */
public interface FornecedorRepository {

    Optional<Fornecedor> findById(EstabelecimentoId estabelecimento, FornecedorId id);

    List<Fornecedor> findAll(EstabelecimentoId estabelecimento);

    List<Fornecedor> findByAtivoTrue(EstabelecimentoId estabelecimento);

    void save(EstabelecimentoId estabelecimento, Fornecedor fornecedor);
}
