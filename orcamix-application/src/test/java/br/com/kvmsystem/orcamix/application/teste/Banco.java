package br.com.kvmsystem.orcamix.application.teste;

import br.com.kvmsystem.orcamix.application.port.AssinaturaRepository;
import br.com.kvmsystem.orcamix.application.port.AtividadeRepository;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.PedidoRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.port.UsuarioRepository;

/**
 * Todas as portas de persistência que o {@link Cenario} usa. Em memória
 * ({@link BancoEmMemoria}) ou em PostgreSQL de verdade (módulo de persistência,
 * por {@link FabricaDeBanco}): os casos de uso não sabem a diferença, e os mesmos
 * testes rodam nos dois.
 */
public final class Banco {

    public final EstabelecimentoRepository estabelecimentos;
    public final UsuarioRepository usuarios;
    public final ItemRepository itens;
    public final FornecedorRepository fornecedores;
    public final FuncionarioRepository funcionarios;
    public final FornecedorItemRepository catalogo;
    public final ContagemRepository contagens;
    public final CotacaoRepository cotacoes;
    public final PedidoRepository pedidos;
    public final HistoricoParaConferir historico;
    public final AtividadeRepository atividades;
    public final AssinaturaRepository assinaturas;
    public final TransactionRunner transacao;

    public Banco(EstabelecimentoRepository estabelecimentos, UsuarioRepository usuarios, ItemRepository itens,
                 FornecedorRepository fornecedores, FuncionarioRepository funcionarios,
                 FornecedorItemRepository catalogo, ContagemRepository contagens, CotacaoRepository cotacoes,
                 PedidoRepository pedidos, HistoricoParaConferir historico, AtividadeRepository atividades,
                 AssinaturaRepository assinaturas, TransactionRunner transacao) {
        this.estabelecimentos = estabelecimentos;
        this.usuarios = usuarios;
        this.itens = itens;
        this.fornecedores = fornecedores;
        this.funcionarios = funcionarios;
        this.catalogo = catalogo;
        this.contagens = contagens;
        this.cotacoes = cotacoes;
        this.pedidos = pedidos;
        this.historico = historico;
        this.atividades = atividades;
        this.assinaturas = assinaturas;
        this.transacao = transacao;
    }
}
