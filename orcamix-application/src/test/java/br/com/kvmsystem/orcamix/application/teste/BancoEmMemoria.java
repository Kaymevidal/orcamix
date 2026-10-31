package br.com.kvmsystem.orcamix.application.teste;

import br.com.kvmsystem.orcamix.application.pagamento.Assinatura;
import br.com.kvmsystem.orcamix.application.pagamento.StatusDaAssinatura;
import br.com.kvmsystem.orcamix.application.port.AssinaturaRepository;
import br.com.kvmsystem.orcamix.application.port.AtividadeRepository;
import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.EstabelecimentoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.NoEstabelecimento;
import br.com.kvmsystem.orcamix.application.port.PedidoRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.application.port.UsuarioRepository;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.TipoDeAtividade;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoItem;
import br.com.kvmsystem.orcamix.domain.estabelecimento.Estabelecimento;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.historico.HistoricoPreco;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.pedido.Pedido;
import br.com.kvmsystem.orcamix.domain.pedido.PedidoId;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Implementa todas as portas de persistência em memória, como o banco de
 * verdade vai se comportar:
 *
 * <ul>
 *   <li>cada linha tem um restaurante dono, e só o dono a enxerga;</li>
 *   <li>gravar por cima de linha de outro restaurante é erro, não sobrescrita;</li>
 *   <li>guarda e devolve <b>cópias</b>: se um caso de uso esquecer o
 *       {@code save()}, a mudança some e o teste pega. As cópias usam os mesmos
 *       construtores de reconstrução que o mapeamento do banco usa.</li>
 * </ul>
 *
 * <p>É o banco padrão do {@link Cenario}. O módulo de persistência troca por
 * PostgreSQL de verdade com {@link FabricaDeBanco}, e os mesmos testes rodam nos dois.
 */
public final class BancoEmMemoria {

    private BancoEmMemoria() {
    }

    /** Um banco vazio. */
    public static Banco novo() {
        TransactionRunner semTransacao = new TransactionRunner() {
            @Override
            public <T> T inTransaction(Supplier<T> work) {
                return work.get();
            }
        };
        return new Banco(new Estabelecimentos(), new Usuarios(), new Itens(), new Fornecedores(),
                new Funcionarios(), new Catalogo(), new Contagens(), new Cotacoes(), new Pedidos(),
                new Historico(), new Atividades(), new Assinaturas(), semTransacao);
    }

    /** Uma tabela em que cada linha pertence a um restaurante. */
    private static final class Tabela<K, V> {

        private record Linha<V>(EstabelecimentoId dono, V valor) {
        }

        private final Map<K, Linha<V>> linhas = new LinkedHashMap<>();
        private final UnaryOperator<V> copia;

        Tabela(UnaryOperator<V> copia) {
            this.copia = copia;
        }

        Optional<V> buscar(EstabelecimentoId estabelecimento, K chave) {
            Linha<V> linha = linhas.get(chave);
            return linha != null && linha.dono().equals(estabelecimento)
                    ? Optional.of(copia.apply(linha.valor()))
                    : Optional.empty();
        }

        List<V> todos(EstabelecimentoId estabelecimento) {
            return linhas.values().stream()
                    .filter(linha -> linha.dono().equals(estabelecimento))
                    .map(linha -> copia.apply(linha.valor()))
                    .toList();
        }

        void gravar(EstabelecimentoId estabelecimento, K chave, V valor) {
            Linha<V> atual = linhas.get(chave);
            if (atual != null && !atual.dono().equals(estabelecimento)) {
                throw new IllegalStateException("tentativa de gravar por cima de dado de outro restaurante: " + chave);
            }
            linhas.put(chave, new Linha<>(estabelecimento, copia.apply(valor)));
        }

        void apagar(EstabelecimentoId estabelecimento, K chave) {
            Linha<V> atual = linhas.get(chave);
            if (atual != null && atual.dono().equals(estabelecimento)) {
                linhas.remove(chave);
            }
        }

        /** Para busca por token: procura em todos os restaurantes e devolve o dono junto. */
        Optional<NoEstabelecimento<V>> procurarEmTodos(Predicate<V> condicao) {
            return linhas.values().stream()
                    .filter(linha -> condicao.test(linha.valor()))
                    .findFirst()
                    .map(linha -> new NoEstabelecimento<>(linha.dono(), copia.apply(linha.valor())));
        }
    }

    public static final class Estabelecimentos implements EstabelecimentoRepository {
        private final Map<EstabelecimentoId, Estabelecimento> dados = new LinkedHashMap<>();

        @Override
        public Optional<Estabelecimento> findById(EstabelecimentoId id) {
            return Optional.ofNullable(dados.get(id)).map(Estabelecimentos::copia);
        }

        @Override
        public void save(Estabelecimento estabelecimento) {
            dados.put(estabelecimento.id(), copia(estabelecimento));
        }

        private static Estabelecimento copia(Estabelecimento e) {
            return new Estabelecimento(e.id(), e.nome(), e.fuso(), e.cidade().orElse(null));
        }
    }

    public static final class Usuarios implements UsuarioRepository {
        private final Map<String, Usuario> porEmail = new LinkedHashMap<>();

        @Override
        public Optional<Usuario> findByEmail(String email) {
            return Optional.ofNullable(porEmail.get(email)).map(Usuarios::copia);
        }

        @Override
        public Optional<Usuario> findById(EstabelecimentoId estabelecimento, UsuarioId id) {
            return porEmail.values().stream()
                    .filter(u -> u.id().equals(id) && u.estabelecimento().equals(estabelecimento))
                    .findFirst().map(Usuarios::copia);
        }

        @Override
        public void save(Usuario usuario) {
            porEmail.put(usuario.email(), copia(usuario));
        }

        private static Usuario copia(Usuario u) {
            return new Usuario(u.id(), u.estabelecimento(), u.nome(), u.email(), u.senhaHash(), u.ativo());
        }
    }

    public static final class Itens implements ItemRepository {
        private final Tabela<ItemId, Item> tabela = new Tabela<>(i -> new Item(i.id(), i.descricao(), i.unidade(),
                i.categoria(), i.localEstoque(), i.consumoSemanal(), i.ativo()));

        @Override
        public Optional<Item> findById(EstabelecimentoId estabelecimento, ItemId id) {
            return tabela.buscar(estabelecimento, id);
        }

        @Override
        public List<Item> findAll(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento);
        }

        @Override
        public List<Item> findByAtivoTrue(EstabelecimentoId estabelecimento) {
            return findAll(estabelecimento).stream().filter(Item::ativo).toList();
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, Item item) {
            tabela.gravar(estabelecimento, item.id(), item);
        }
    }

    public static final class Fornecedores implements FornecedorRepository {
        private final Tabela<FornecedorId, Fornecedor> tabela = new Tabela<>(f -> new Fornecedor(f.id(), f.nome(),
                f.telefoneWhatsapp(), f.email(), f.observacoes(), f.ativo()));

        @Override
        public Optional<Fornecedor> findById(EstabelecimentoId estabelecimento, FornecedorId id) {
            return tabela.buscar(estabelecimento, id);
        }

        @Override
        public List<Fornecedor> findAll(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento);
        }

        @Override
        public List<Fornecedor> findByAtivoTrue(EstabelecimentoId estabelecimento) {
            return findAll(estabelecimento).stream().filter(Fornecedor::ativo).toList();
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, Fornecedor fornecedor) {
            tabela.gravar(estabelecimento, fornecedor.id(), fornecedor);
        }
    }

    public static final class Funcionarios implements FuncionarioRepository {
        private final Tabela<FuncionarioId, Funcionario> tabela = new Tabela<>(f -> new Funcionario(f.id(),
                f.nome(), f.telefoneWhatsapp(), f.ativo()));

        @Override
        public Optional<Funcionario> findById(EstabelecimentoId estabelecimento, FuncionarioId id) {
            return tabela.buscar(estabelecimento, id);
        }

        @Override
        public List<Funcionario> findAll(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento);
        }

        @Override
        public List<Funcionario> findByAtivoTrue(EstabelecimentoId estabelecimento) {
            return findAll(estabelecimento).stream().filter(Funcionario::ativo).toList();
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, Funcionario funcionario) {
            tabela.gravar(estabelecimento, funcionario.id(), funcionario);
        }
    }

    public static final class Catalogo implements FornecedorItemRepository {
        private final Tabela<List<Object>, FornecedorItem> tabela = new Tabela<>(UnaryOperator.identity());

        @Override
        public List<FornecedorItem> findAll(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento);
        }

        @Override
        public List<FornecedorItem> findByFornecedor(EstabelecimentoId estabelecimento, FornecedorId fornecedor) {
            return findAll(estabelecimento).stream().filter(v -> v.fornecedor().equals(fornecedor)).toList();
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, FornecedorItem vinculo) {
            tabela.gravar(estabelecimento, List.of(vinculo.fornecedor(), vinculo.item()), vinculo);
        }

        @Override
        public void delete(EstabelecimentoId estabelecimento, FornecedorId fornecedor, ItemId item) {
            tabela.apagar(estabelecimento, List.of(fornecedor, item));
        }
    }

    public static final class Contagens implements ContagemRepository {
        private final Tabela<ContagemId, Contagem> tabela = new Tabela<>(Contagens::copia);

        @Override
        public Optional<Contagem> findById(EstabelecimentoId estabelecimento, ContagemId id) {
            return tabela.buscar(estabelecimento, id);
        }

        @Override
        public Optional<Contagem> findAberta(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento).stream().filter(Contagem::aberta).findFirst();
        }

        @Override
        public Optional<Contagem> findMaisRecente(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento).stream().reduce((anterior, posterior) -> posterior);
        }

        @Override
        public Optional<NoEstabelecimento<Contagem>> findByTokenDeLista(String token) {
            return tabela.procurarEmTodos(c -> c.listaPorToken(token).isPresent());
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, Contagem contagem) {
            tabela.gravar(estabelecimento, contagem.id(), contagem);
        }

        private static Contagem copia(Contagem c) {
            List<ListaDeContagem> listas = c.listas().stream()
                    .map(l -> new ListaDeContagem(l.id(), l.funcionario(), l.token(), l.itens(), l.status(),
                            l.quantidadesInformadas(), l.recebidaEm().orElse(null)))
                    .toList();
            return new Contagem(c.id(), c.data(), c.responsavel(), c.status(), c.estoqueContado(), listas);
        }
    }

    public static final class Cotacoes implements CotacaoRepository {
        private final Tabela<CotacaoId, Cotacao> tabela = new Tabela<>(Cotacoes::copia);

        @Override
        public Optional<Cotacao> findById(EstabelecimentoId estabelecimento, CotacaoId id) {
            return tabela.buscar(estabelecimento, id);
        }

        @Override
        public Optional<Cotacao> findEmAndamento(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento).stream().filter(c -> c.status().emAndamento()).findFirst();
        }

        @Override
        public Optional<Cotacao> findMaisRecente(EstabelecimentoId estabelecimento) {
            return tabela.todos(estabelecimento).stream().reduce((anterior, posterior) -> posterior);
        }

        @Override
        public Optional<NoEstabelecimento<Cotacao>> findByToken(String token) {
            return tabela.procurarEmTodos(c -> c.fornecedorPorToken(token).isPresent());
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, Cotacao cotacao) {
            tabela.gravar(estabelecimento, cotacao.id(), cotacao);
        }

        private static Cotacao copia(Cotacao c) {
            List<CotacaoFornecedor> partes = c.fornecedores().stream()
                    .map(p -> new CotacaoFornecedor(p.fornecedor(), p.token().orElse(null),
                            p.respondidaEm().orElse(null),
                            p.itens().stream()
                                    .map(i -> new CotacaoItem(i.item(), i.quantidadeSolicitada(), i.situacao(),
                                            i.precoUnitario(), i.observacao()))
                                    .toList()))
                    .toList();
            return new Cotacao(c.id(), c.contagem(), c.dataAbertura(), c.prazoLimite(), c.status(), partes,
                    c.escolhasManuais());
        }
    }

    public static final class Pedidos implements PedidoRepository {
        private final Tabela<PedidoId, Pedido> tabela = new Tabela<>(p -> new Pedido(p.id(), p.cotacao(),
                p.fornecedor(), p.data(), p.status(), p.itens()));

        @Override
        public Optional<Pedido> findById(EstabelecimentoId estabelecimento, PedidoId id) {
            return tabela.buscar(estabelecimento, id);
        }

        @Override
        public List<Pedido> findByCotacao(EstabelecimentoId estabelecimento, CotacaoId cotacao) {
            return tabela.todos(estabelecimento).stream().filter(p -> p.cotacao().equals(cotacao)).toList();
        }

        /** A compra mais recente é a da cotação cujo último pedido foi gravado por último. */
        @Override
        public List<Pedido> findUltimasCompras(EstabelecimentoId estabelecimento, int compras) {
            List<Pedido> todos = tabela.todos(estabelecimento);
            Map<CotacaoId, Integer> ultimaPosicao = new LinkedHashMap<>();
            for (int i = 0; i < todos.size(); i++) {
                ultimaPosicao.put(todos.get(i).cotacao(), i);
            }
            List<CotacaoId> recentes = ultimaPosicao.entrySet().stream()
                    .sorted(Map.Entry.<CotacaoId, Integer>comparingByValue().reversed())
                    .limit(compras)
                    .map(Map.Entry::getKey)
                    .toList();
            List<Pedido> resultado = new ArrayList<>();
            recentes.forEach(cotacao -> todos.stream().filter(p -> p.cotacao().equals(cotacao))
                    .forEach(resultado::add));
            return resultado;
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, Pedido pedido) {
            tabela.gravar(estabelecimento, pedido.id(), pedido);
        }
    }

    public static final class Historico implements HistoricoParaConferir {
        private record Registro(EstabelecimentoId dono, HistoricoPreco preco) {
        }

        private final List<Registro> dados = new ArrayList<>();

        @Override
        public Optional<BigDecimal> findUltimoPreco(EstabelecimentoId estabelecimento, ItemId item,
                                                    FornecedorId fornecedor) {
            return dados.stream()
                    .filter(r -> r.dono().equals(estabelecimento))
                    .map(Registro::preco)
                    .filter(h -> h.item().equals(item) && h.fornecedor().equals(fornecedor))
                    .reduce((anterior, posterior) ->
                            posterior.data().isBefore(anterior.data()) ? anterior : posterior)
                    .map(HistoricoPreco::preco);
        }

        /** Mais recente por data; na mesma data, vale o último registrado — como no banco. */
        @Override
        public Map<ItemId, BigDecimal> findUltimosPrecos(EstabelecimentoId estabelecimento) {
            Map<ItemId, HistoricoPreco> ultimo = new LinkedHashMap<>();
            dados.stream()
                    .filter(r -> r.dono().equals(estabelecimento))
                    .map(Registro::preco)
                    .forEach(h -> ultimo.merge(h.item(), h,
                            (anterior, posterior) -> posterior.data().isBefore(anterior.data()) ? anterior : posterior));
            Map<ItemId, BigDecimal> precos = new LinkedHashMap<>();
            ultimo.forEach((item, h) -> precos.put(item, h.preco()));
            return precos;
        }

        @Override
        public void save(EstabelecimentoId estabelecimento, HistoricoPreco preco) {
            dados.add(new Registro(estabelecimento, preco));
        }

        @Override
        public List<HistoricoPreco> todos(EstabelecimentoId estabelecimento) {
            return dados.stream().filter(r -> r.dono().equals(estabelecimento)).map(Registro::preco).toList();
        }
    }

    public static final class Assinaturas implements AssinaturaRepository {
        private final Map<EstabelecimentoId, Assinatura> porEstabelecimento = new LinkedHashMap<>();
        private final Map<String, EstabelecimentoId> porIdExterno = new LinkedHashMap<>();

        @Override
        public void save(Assinatura assinatura) {
            Assinatura copia = copia(assinatura);
            porEstabelecimento.put(copia.estabelecimento(), copia);
            porIdExterno.put(copia.idExterno(), copia.estabelecimento());
        }

        @Override
        public Optional<Assinatura> findByEstabelecimento(EstabelecimentoId estabelecimento) {
            return Optional.ofNullable(porEstabelecimento.get(estabelecimento)).map(Assinaturas::copia);
        }

        @Override
        public Optional<Assinatura> findByIdExterno(String idExterno) {
            EstabelecimentoId id = porIdExterno.get(idExterno);
            return id == null ? Optional.empty() : findByEstabelecimento(id);
        }

        @Override
        public long contarComStatus(StatusDaAssinatura status) {
            return porEstabelecimento.values().stream().filter(a -> a.status() == status).count();
        }

        private static Assinatura copia(Assinatura a) {
            return new Assinatura(a.estabelecimento(), a.plano(), a.status(), a.valor(), a.idExterno(),
                    a.criadoEm(), a.atualizadoEm(), a.termosAceitosEm(), a.versaoDosTermos());
        }
    }

    /** Só acrescenta, como a tabela de verdade. A {@code Atividade} é imutável: não precisa de cópia. */
    public static final class Atividades implements AtividadeRepository {
        private record Registro(EstabelecimentoId dono, Atividade atividade, long ordem) {
        }

        private final List<Registro> dados = new ArrayList<>();

        @Override
        public void add(EstabelecimentoId estabelecimento, Atividade atividade) {
            if (dados.stream().anyMatch(r -> r.atividade().id().equals(atividade.id()))) {
                throw new IllegalStateException("atividade já registrada: " + atividade.id());
            }
            dados.add(new Registro(estabelecimento, atividade, dados.size()));
        }

        @Override
        public List<Atividade> findRecentes(EstabelecimentoId estabelecimento, Set<TipoDeAtividade> tipos,
                                            int limite, int deslocamento) {
            return dados.stream()
                    .filter(r -> r.dono().equals(estabelecimento))
                    .filter(r -> tipos.isEmpty() || tipos.contains(r.atividade().tipo()))
                    .sorted(Comparator.comparing((Registro r) -> r.atividade().quando())
                            .thenComparingLong(Registro::ordem)
                            .reversed())
                    .skip(deslocamento)
                    .limit(limite)
                    .map(Registro::atividade)
                    .toList();
        }
    }
}
