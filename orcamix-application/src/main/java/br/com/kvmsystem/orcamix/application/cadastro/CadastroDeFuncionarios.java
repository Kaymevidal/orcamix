package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.application.auditoria.Detalhe;
import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.erro.ErroDeAplicacao;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;

import java.util.Comparator;
import java.util.List;

/** Cadastro dos funcionários que recebem listas de contagem. Funcionário nunca é apagado, só desativado. */
public final class CadastroDeFuncionarios {

    private final FuncionarioRepository funcionarios;
    private final TransactionRunner transacao;
    private final RegistroDeAtividades registro;

    public CadastroDeFuncionarios(FuncionarioRepository funcionarios, TransactionRunner transacao,
                                  RegistroDeAtividades registro) {
        this.funcionarios = funcionarios;
        this.transacao = transacao;
        this.registro = registro;
    }

    /** @param telefoneWhatsapp como o usuário digitou; "(15) 98888-7777" vira "+5515988887777" */
    public FuncionarioId cadastrar(EstabelecimentoId estabelecimento, String nome, String telefoneWhatsapp) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        Funcionario funcionario = ErroDeAplicacao.validando(() ->
                new Funcionario(FuncionarioId.novo(), nome, telefone, true));
        transacao.runInTransaction(() -> {
            funcionarios.save(estabelecimento, funcionario);
            registro.peloUsuario(estabelecimento, TipoDeAtividade.FUNCIONARIO_CADASTRADO, funcionario.nome());
        });
        return funcionario.id();
    }

    public void alterar(EstabelecimentoId estabelecimento, FuncionarioId id, String nome, String telefoneWhatsapp) {
        String telefone = TelefoneWhatsapp.normalizar(telefoneWhatsapp);
        transacao.runInTransaction(() -> {
            Funcionario funcionario = carregar(estabelecimento, id);
            String nomeAntes = funcionario.nome();
            String telefoneAntes = funcionario.telefoneWhatsapp();
            ErroDeAplicacao.validando(() -> {
                funcionario.alterarNome(nome);
                funcionario.alterarTelefoneWhatsapp(telefone);
            });
            funcionarios.save(estabelecimento, funcionario);
            Detalhe detalhe = Detalhe.mudancas()
                    .campo("nome", nomeAntes, funcionario.nome())
                    .sigiloso("WhatsApp alterado", telefoneAntes, funcionario.telefoneWhatsapp());
            if (!detalhe.nadaMudou()) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.FUNCIONARIO_ALTERADO, detalhe.de(nomeAntes));
            }
        });
    }

    public void desativar(EstabelecimentoId estabelecimento, FuncionarioId id) {
        transacao.runInTransaction(() -> {
            Funcionario funcionario = carregar(estabelecimento, id);
            boolean estavaAtivo = funcionario.ativo();
            funcionario.desativar();
            funcionarios.save(estabelecimento, funcionario);
            if (estavaAtivo) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.FUNCIONARIO_DESATIVADO, funcionario.nome());
            }
        });
    }

    public void reativar(EstabelecimentoId estabelecimento, FuncionarioId id) {
        transacao.runInTransaction(() -> {
            Funcionario funcionario = carregar(estabelecimento, id);
            boolean estavaAtivo = funcionario.ativo();
            funcionario.reativar();
            funcionarios.save(estabelecimento, funcionario);
            if (!estavaAtivo) {
                registro.peloUsuario(estabelecimento, TipoDeAtividade.FUNCIONARIO_REATIVADO, funcionario.nome());
            }
        });
    }

    /** Todos os funcionários, inclusive os desativados, por ordem alfabética — para a tela de cadastro. */
    public List<Funcionario> listarTodos(EstabelecimentoId estabelecimento) {
        return funcionarios.findAll(estabelecimento).stream()
                .sorted(Comparator.comparing(Funcionario::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Funcionario> listarAtivos(EstabelecimentoId estabelecimento) {
        return funcionarios.findByAtivoTrue(estabelecimento).stream()
                .sorted(Comparator.comparing(Funcionario::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Funcionario carregar(EstabelecimentoId estabelecimento, FuncionarioId id) {
        return funcionarios.findById(estabelecimento, id)
                .orElseThrow(() -> new ErroDeAplicacao(Erro.FUNCIONARIO_NAO_ENCONTRADO, "funcionário " + id));
    }
}
