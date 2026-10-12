package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;

import java.util.Comparator;
import java.util.List;

/** Cadastro dos funcionários que recebem listas de contagem. Funcionário nunca é apagado, só desativado. */
public final class CadastroDeFuncionarios {

    private final FuncionarioRepository funcionarios;
    private final TransactionRunner transacao;

    public CadastroDeFuncionarios(FuncionarioRepository funcionarios, TransactionRunner transacao) {
        this.funcionarios = funcionarios;
        this.transacao = transacao;
    }

    /** @param telefoneWhatsapp como o usuário digitou; "(15) 98888-7777" vira "+5515988887777" */
    public FuncionarioId cadastrar(String nome, String telefoneWhatsapp) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        Funcionario funcionario = ErroDeAplicacao.validando(() ->
                new Funcionario(FuncionarioId.novo(), nome, telefone, true));
        transacao.runInTransaction(() -> funcionarios.save(funcionario));
        return funcionario.id();
    }

    public void alterar(FuncionarioId id, String nome, String telefoneWhatsapp) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        transacao.runInTransaction(() -> {
            Funcionario funcionario = carregar(id);
            ErroDeAplicacao.validando(() -> {
                funcionario.alterarNome(nome);
                funcionario.alterarTelefoneWhatsapp(telefone);
            });
            funcionarios.save(funcionario);
        });
    }

    public void desativar(FuncionarioId id) {
        transacao.runInTransaction(() -> {
            Funcionario funcionario = carregar(id);
            funcionario.desativar();
            funcionarios.save(funcionario);
        });
    }

    public void reativar(FuncionarioId id) {
        transacao.runInTransaction(() -> {
            Funcionario funcionario = carregar(id);
            funcionario.reativar();
            funcionarios.save(funcionario);
        });
    }

    public List<Funcionario> listarAtivos() {
        return funcionarios.findByAtivoTrue().stream()
                .sorted(Comparator.comparing(Funcionario::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Funcionario carregar(FuncionarioId id) {
        return funcionarios.findById(id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FUNCIONARIO_NAO_ENCONTRADO, "funcionário " + id));
    }
}
