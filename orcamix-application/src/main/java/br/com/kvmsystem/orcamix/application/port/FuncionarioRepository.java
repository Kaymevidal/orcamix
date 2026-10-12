package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;

import java.util.List;
import java.util.Optional;

/** Funcionários cadastrados. Não existe delete: funcionário sai de uso com {@code desativar()}. */
public interface FuncionarioRepository {

    Optional<Funcionario> findById(FuncionarioId id);

    List<Funcionario> findAll();

    List<Funcionario> findByAtivoTrue();

    void save(Funcionario funcionario);
}
