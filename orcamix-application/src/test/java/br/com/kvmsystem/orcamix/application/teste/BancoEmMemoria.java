package br.com.kvmsystem.orcamix.application.teste;

import br.com.kvmsystem.orcamix.application.port.ContagemRepository;
import br.com.kvmsystem.orcamix.application.port.CotacaoRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorItemRepository;
import br.com.kvmsystem.orcamix.application.port.FornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.FuncionarioRepository;
import br.com.kvmsystem.orcamix.application.port.HistoricoPrecoRepository;
import br.com.kvmsystem.orcamix.application.port.ItemRepository;
import br.com.kvmsystem.orcamix.application.port.PedidoRepository;
import br.com.kvmsystem.orcamix.application.port.TransactionRunner;
import br.com.kvmsystem.orcamix.domain.contagem.Contagem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.contagem.ListaDeContagem;
import br.com.kvmsystem.orcamix.domain.cotacao.Cotacao;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoFornecedor;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoItem;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Implementa todas as portas de persistência em memória.
 *
 * <p>Guarda e devolve <b>cópias</b> das entidades, como um banco de verdade: se
 * um caso de uso esquecer o {@code save()}, a mudança some e o teste pega. As
 * cópias usam os mesmos construtores de reconstrução que o mapper JPA vai usar.
 */
public final class BancoEmMemoria {

    public final Itens itens = new Itens();
    public final Fornecedores fornecedores = new Fornecedores();
    public final Funcionarios funcionarios = new Funcionarios();
    public final Catalogo catalogo = new Catalogo();
    public final Contagens contagens = new Contagens();
    public final Cotacoes cotacoes = new Cotacoes();
    public final Pedidos pedidos = new Pedidos();
    public final Historico historico = new Historico();
    public final TransactionRunner transacao = new TransactionRunner() {
        @Override
        public <T> T inTransaction(Supplier<T> work) {
            return work.get();
        }
    };

    public static final class Itens implements ItemRepository {
        private final Map<ItemId, Item> dados = new LinkedHashMap<>();

        @Override
        public Optional<Item> findById(ItemId id) {
            return Optional.ofNullable(dados.get(id)).map(Itens::copia);
        }

        @Override
        public List<Item> findAll() {
            return dados.values().stream().map(Itens::copia).toList();
        }

        @Override
        public List<Item> findByAtivoTrue() {
            return findAll().stream().filter(Item::ativo).toList();
        }

        @Override
        public void save(Item item) {
            dados.put(item.id(), copia(item));
        }

        private static Item copia(Item i) {
            return new Item(i.id(), i.descricao(), i.unidade(), i.categoria(), i.localEstoque(), i.consumoSemanal(),
                    i.ativo());
        }
    }

    public static final class Fornecedores implements FornecedorRepository {
        private final Map<FornecedorId, Fornecedor> dados = new LinkedHashMap<>();

        @Override
        public Optional<Fornecedor> findById(FornecedorId id) {
            return Optional.ofNullable(dados.get(id)).map(Fornecedores::copia);
        }

        @Override
        public List<Fornecedor> findAll() {
            return dados.values().stream().map(Fornecedores::copia).toList();
        }

        @Override
        public List<Fornecedor> findByAtivoTrue() {
            return findAll().stream().filter(Fornecedor::ativo).toList();
        }

        @Override
        public void save(Fornecedor fornecedor) {
            dados.put(fornecedor.id(), copia(fornecedor));
        }

        private static Fornecedor copia(Fornecedor f) {
            return new Fornecedor(f.id(), f.nome(), f.telefoneWhatsapp(), f.email(), f.observacoes(), f.ativo());
        }
    }

    public static final class Catalogo implements FornecedorItemRepository {
        private final Map<List<Object>, FornecedorItem> dados = new LinkedHashMap<>();

        @Override
        public List<FornecedorItem> findAll() {
            return List.copyOf(dados.values());
        }

        @Override
        public List<FornecedorItem> findByFornecedor(FornecedorId fornecedor) {
            return dados.values().stream().filter(v -> v.fornecedor().equals(fornecedor)).toList();
        }

        @Override
        public void save(FornecedorItem vinculo) {
            dados.put(List.of(vinculo.fornecedor(), vinculo.item()), vinculo);
        }

        @Override
        public void delete(FornecedorId fornecedor, ItemId item) {
            dados.remove(List.of(fornecedor, item));
        }
    }

    public static final class Contagens implements ContagemRepository {
        private final Map<ContagemId, Contagem> dados = new LinkedHashMap<>();

        @Override
        public Optional<Contagem> findById(ContagemId id) {
            return Optional.ofNullable(dados.get(id)).map(Contagens::copia);
        }

        @Override
        public Optional<Contagem> findAberta() {
            return dados.values().stream().filter(Contagem::aberta).findFirst().map(Contagens::copia);
        }

        @Override
        public Optional<Contagem> findByTokenDeLista(String token) {
            return dados.values().stream()
                    .filter(c -> c.listaPorToken(token).isPresent())
                    .findFirst()
                    .map(Contagens::copia);
        }

        @Override
        public void save(Contagem contagem) {
            dados.put(contagem.id(), copia(contagem));
        }

        private static Contagem copia(Contagem c) {
            List<ListaDeContagem> listas = c.listas().stream()
                    .map(l -> new ListaDeContagem(l.id(), l.funcionario(), l.token(), l.itens(), l.status(),
                            l.quantidadesInformadas(), l.recebidaEm().orElse(null)))
                    .toList();
            return new Contagem(c.id(), c.data(), c.responsavel(), c.status(), c.estoqueContado(), listas);
        }
    }

    public static final class Funcionarios implements FuncionarioRepository {
        private final Map<FuncionarioId, Funcionario> dados = new LinkedHashMap<>();

        @Override
        public Optional<Funcionario> findById(FuncionarioId id) {
            return Optional.ofNullable(dados.get(id)).map(Funcionarios::copia);
        }

        @Override
        public List<Funcionario> findAll() {
            return dados.values().stream().map(Funcionarios::copia).toList();
        }

        @Override
        public List<Funcionario> findByAtivoTrue() {
            return findAll().stream().filter(Funcionario::ativo).toList();
        }

        @Override
        public void save(Funcionario funcionario) {
            dados.put(funcionario.id(), copia(funcionario));
        }

        private static Funcionario copia(Funcionario f) {
            return new Funcionario(f.id(), f.nome(), f.telefoneWhatsapp(), f.ativo());
        }
    }

    public static final class Cotacoes implements CotacaoRepository {
        private final Map<CotacaoId, Cotacao> dados = new LinkedHashMap<>();

        @Override
        public Optional<Cotacao> findById(CotacaoId id) {
            return Optional.ofNullable(dados.get(id)).map(Cotacoes::copia);
        }

        @Override
        public Optional<Cotacao> findEmAndamento() {
            return dados.values().stream().filter(c -> c.status().emAndamento()).findFirst().map(Cotacoes::copia);
        }

        @Override
        public Optional<Cotacao> findByToken(String token) {
            return dados.values().stream()
                    .filter(c -> c.fornecedorPorToken(token).isPresent())
                    .findFirst()
                    .map(Cotacoes::copia);
        }

        @Override
        public void save(Cotacao cotacao) {
            dados.put(cotacao.id(), copia(cotacao));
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
        private final Map<PedidoId, Pedido> dados = new LinkedHashMap<>();

        @Override
        public Optional<Pedido> findById(PedidoId id) {
            return Optional.ofNullable(dados.get(id)).map(Pedidos::copia);
        }

        @Override
        public List<Pedido> findByCotacao(CotacaoId cotacao) {
            return dados.values().stream().filter(p -> p.cotacao().equals(cotacao)).map(Pedidos::copia).toList();
        }

        @Override
        public void save(Pedido pedido) {
            dados.put(pedido.id(), copia(pedido));
        }

        private static Pedido copia(Pedido p) {
            return new Pedido(p.id(), p.cotacao(), p.fornecedor(), p.data(), p.status(), p.itens());
        }
    }

    public static final class Historico implements HistoricoPrecoRepository {
        private final List<HistoricoPreco> dados = new ArrayList<>();

        @Override
        public Optional<BigDecimal> findUltimoPreco(ItemId item, FornecedorId fornecedor) {
            return dados.stream()
                    .filter(h -> h.item().equals(item) && h.fornecedor().equals(fornecedor))
                    .max(Comparator.comparing(HistoricoPreco::data))
                    .map(HistoricoPreco::preco);
        }

        @Override
        public void save(HistoricoPreco preco) {
            dados.add(preco);
        }

        public List<HistoricoPreco> todos() {
            return List.copyOf(dados);
        }
    }
}
