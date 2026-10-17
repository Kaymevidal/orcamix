package br.com.kvmsystem.orcamix.persistence;

import br.com.kvmsystem.orcamix.application.port.AssinaturaRepository;
import br.com.kvmsystem.orcamix.application.port.AtividadeRepository;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.PedidoRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.port.UsuarioRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

/**
 * Todas as portas de persistência, montadas sobre um {@code DataSource}. É o
 * único ponto de entrada do módulo: a camada web chama {@link #sobre} (ou passa
 * o {@code JdbcClient} e o gerente de transação que já tem) e entrega cada
 * repositório aos casos de uso.
 *
 * <p>O schema vem do Flyway ({@code db/migration}); quem sobe a aplicação roda
 * as migrations antes de usar isto.
 */
public final class PersistenciaJdbc {

    private final EstabelecimentoRepository estabelecimentos;
    private final UsuarioRepository usuarios;
    private final ItemRepository itens;
    private final FornecedorRepository fornecedores;
    private final FuncionarioRepository funcionarios;
    private final FornecedorItemRepository catalogo;
    private final ContagemRepository contagens;
    private final CotacaoRepository cotacoes;
    private final PedidoRepository pedidos;
    private final HistoricoPrecoRepository historico;
    private final AtividadeRepository atividades;
    private final AssinaturaRepository assinaturas;
    private final TransactionRunner transacao;

    public PersistenciaJdbc(JdbcClient jdbc, PlatformTransactionManager gerenteDeTransacao) {
        TransactionTemplate template = new TransactionTemplate(gerenteDeTransacao);
        this.estabelecimentos = new EstabelecimentoRepositoryJdbc(jdbc);
        this.usuarios = new UsuarioRepositoryJdbc(jdbc);
        this.itens = new ItemRepositoryJdbc(jdbc);
        this.fornecedores = new FornecedorRepositoryJdbc(jdbc);
        this.funcionarios = new FuncionarioRepositoryJdbc(jdbc);
        this.catalogo = new FornecedorItemRepositoryJdbc(jdbc);
        this.contagens = new ContagemRepositoryJdbc(jdbc, template);
        this.cotacoes = new CotacaoRepositoryJdbc(jdbc, template);
        this.pedidos = new PedidoRepositoryJdbc(jdbc, template);
        this.historico = new HistoricoPrecoRepositoryJdbc(jdbc);
        this.atividades = new AtividadeRepositoryJdbc(jdbc);
        this.assinaturas = new AssinaturaRepositoryJdbc(jdbc);
        this.transacao = new TransactionRunnerSpring(template);
    }

    /** Com o gerente de transação padrão do JDBC, para quem não tem um próprio. */
    public static PersistenciaJdbc sobre(DataSource dataSource) {
        return new PersistenciaJdbc(JdbcClient.create(dataSource), new DataSourceTransactionManager(dataSource));
    }

    public EstabelecimentoRepository estabelecimentos() {
        return estabelecimentos;
    }

    public UsuarioRepository usuarios() {
        return usuarios;
    }

    public ItemRepository itens() {
        return itens;
    }

    public FornecedorRepository fornecedores() {
        return fornecedores;
    }

    public FuncionarioRepository funcionarios() {
        return funcionarios;
    }

    public FornecedorItemRepository catalogo() {
        return catalogo;
    }

    public ContagemRepository contagens() {
        return contagens;
    }

    public CotacaoRepository cotacoes() {
        return cotacoes;
    }

    public PedidoRepository pedidos() {
        return pedidos;
    }

    public HistoricoPrecoRepository historico() {
        return historico;
    }

    public AtividadeRepository atividades() {
        return atividades;
    }

    public AssinaturaRepository assinaturas() {
        return assinaturas;
    }

    public TransactionRunner transacao() {
        return transacao;
    }
}
