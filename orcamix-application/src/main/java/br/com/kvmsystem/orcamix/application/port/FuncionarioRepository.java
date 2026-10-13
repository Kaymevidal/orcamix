package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;

import java.util.List;
import java.util.Optional;

/** Funcionários cadastrados. Não existe delete: funcionário sai de uso com {@code desativar()}. */
public interface FuncionarioRepository {

    Optional<Funcionario> findById(EstabelecimentoId estabelecimento, FuncionarioId id);

    List<Funcionario> findAll(EstabelecimentoId estabelecimento);

    List<Funcionario> findByAtivoTrue(EstabelecimentoId estabelecimento);

    void save(EstabelecimentoId estabelecimento, Funcionario funcionario);
}
