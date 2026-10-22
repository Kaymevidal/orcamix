package br.com.kvmsystem.orcamix.application.teste;

import br.com.kvmsystem.orcamix.application.auditoria.RegistroDeAtividades;
import br.com.kvmsystem.orcamix.application.auditoria.TrilhaDeAuditoria;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeFuncionarios;
import br.com.kvmsystem.orcamix.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.orcamix.application.conta.AdministracaoDeContas;
import br.com.kvmsystem.orcamix.application.conta.Autenticacao;
import br.com.kvmsystem.orcamix.application.contagem.ContagemDeEstoque;
import br.com.kvmsystem.orcamix.application.contagem.ListasDeContagem;
import br.com.kvmsystem.orcamix.application.contagem.PaginaDeContagem;
import br.com.kvmsystem.orcamix.application.cotacao.PaginaDeCotacao;
import br.com.kvmsystem.orcamix.application.cotacao.PainelDeComparacao;
import br.com.kvmsystem.orcamix.application.cotacao.PrecoInformado;
import br.com.kvmsystem.orcamix.application.cotacao.RodadaDeCotacao;
import br.com.kvmsystem.orcamix.application.pedido.FechamentoDePedidos;
import br.com.kvmsystem.orcamix.application.port.CodificadorDeSenha;
import br.com.kvmsystem.orcamix.application.port.EnderecosPublicos;
import br.com.kvmsystem.orcamix.application.port.GeradorDeToken;
import br.com.kvmsystem.orcamix.application.port.SessaoAtual;
import br.com.kvmsystem.orcamix.application.importacao.ImportacaoDePlanilha;
import br.com.kvmsystem.orcamix.application.semana.AndamentoDaSemana;
import br.com.kvmsystem.orcamix.application.semana.IndicadoresDaSemana;
import br.com.kvmsystem.orcamix.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.orcamix.domain.auditoria.Atividade;
import br.com.kvmsystem.orcamix.domain.auditoria.Autor;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.cotacao.CotacaoId;
import br.com.kvmsystem.orcamix.domain.estabelecimento.EstabelecimentoId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import br.com.kvmsystem.orcamix.domain.usuario.Usuario;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Monta todos os casos de uso sobre o banco do teste ({@link FabricaDeBanco}:
 * em memória, ou PostgreSQL quando rodado pelo módulo de persistência), com tokens previsíveis
 * ({@code tok1}, {@code tok2}…, na ordem em que são gerados) e um relógio que o
 * teste avança. Já nasce com a conta do restaurante do João
 * ({@link #restaurante}), criada pelo comando de administração.
 *
 * <p>Catálogo padrão ({@link #comCatalogo()}):
 * <pre>
 *   item     unidade  consumo  local        Atacado Bom Preço   Hortifruti Silva
 *   arroz    kg       20       Despensa     saco de 5           —
 *   feijão   kg       10       Despensa     avulso              —
 *   tomate   cx       10       Câmara fria  de 4 em 4           avulso
 *   óleo     L        6        Despensa     avulso              —
 *   sal      kg       2        Despensa     —                   —
 * </pre>
 * Funcionários: Maria e Pedro.
 */
public final class Cenario {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** Domingo, 11/10/2026, 18h — hora da contagem. */
    public static final Instant DOMINGO = ZonedDateTime.of(2026, 10, 11, 18, 0, 0, 0, FUSO).toInstant();
    /** Terça, 13/10/2026, 18h — prazo da cotação. */
    public static final Instant PRAZO = ZonedDateTime.of(2026, 10, 13, 18, 0, 0, 0, FUSO).toInstant();

    public final Banco banco = FabricaDeBanco.padrao();
    public final Relogio relogio = new Relogio(DOMINGO);
    public final CodificadorFalso codificador = new CodificadorFalso();
    public final MensagemWhatsapp mensagens = new MensagemWhatsapp();
    public final GeradorDeToken tokens = new GeradorDeToken() {
        private int proximo = 1;

        @Override
        public String novo() {
            return "tok" + proximo++;
        }
    };
    public final EnderecosPublicos enderecos = new EnderecosPublicos() {
        @Override
        public URI paginaDeCotacao(String token) {
            return URI.create("https://orcamix.teste/c/" + token);
        }

        @Override
        public URI paginaDeContagem(String token) {
            return URI.create("https://orcamix.teste/l/" + token);
        }
    };

    /** Quem está logado em cada restaurante: o dono da conta, assim que ela é criada. */
    public final SessaoDeTeste sessao = new SessaoDeTeste();
    public final RegistroDeAtividades registro = new RegistroDeAtividades(banco.atividades, sessao, relogio);
    public final TrilhaDeAuditoria trilha = new TrilhaDeAuditoria(banco.atividades, registro);

    public final AdministracaoDeContas contas = new AdministracaoDeContas(banco.estabelecimentos, banco.usuarios,
            codificador, banco.transacao);
    public final Autenticacao autenticacao = new Autenticacao(banco.usuarios, codificador, registro);
    public final CadastroDeItens cadastroDeItens = new CadastroDeItens(banco.itens, banco.transacao, registro);
    public final CadastroDeFornecedores cadastroDeFornecedores =
            new CadastroDeFornecedores(banco.fornecedores, banco.itens, banco.catalogo, banco.transacao, registro);
    public final CadastroDeFuncionarios cadastroDeFuncionarios =
            new CadastroDeFuncionarios(banco.funcionarios, banco.transacao, registro);
    public final ContagemDeEstoque contagem = new ContagemDeEstoque(banco.contagens, banco.cotacoes, banco.itens,
            banco.estabelecimentos, banco.transacao, relogio, registro);
    public final ListasDeContagem listas = new ListasDeContagem(banco.contagens, banco.itens, banco.funcionarios,
            tokens, enderecos, banco.transacao, mensagens, registro);
    public final PaginaDeContagem paginaDeContagem = new PaginaDeContagem(banco.contagens, banco.itens,
            banco.funcionarios, banco.estabelecimentos, banco.transacao, relogio, registro);
    public final RodadaDeCotacao rodada = new RodadaDeCotacao(banco.contagens, banco.itens, banco.fornecedores,
            banco.catalogo, banco.cotacoes, banco.estabelecimentos, tokens, enderecos, banco.transacao, relogio,
            mensagens, registro);
    public final PaginaDeCotacao paginaDeCotacao = new PaginaDeCotacao(banco.cotacoes, banco.itens,
            banco.fornecedores, banco.estabelecimentos, banco.transacao, relogio, registro);
    public final PainelDeComparacao painel = new PainelDeComparacao(banco.cotacoes, banco.itens, banco.fornecedores,
            banco.historico, banco.transacao, registro);
    public final AndamentoDaSemana andamento = new AndamentoDaSemana(banco.contagens, banco.cotacoes);
    public final IndicadoresDaSemana indicadores = new IndicadoresDaSemana(banco.pedidos, banco.contagens,
            banco.historico);
    public final ImportacaoDePlanilha importacao = new ImportacaoDePlanilha(banco.itens, banco.contagens,
            banco.estabelecimentos, banco.transacao, relogio, registro);
    public final FechamentoDePedidos fechamento = new FechamentoDePedidos(banco.cotacoes, banco.pedidos, banco.itens,
            banco.fornecedores, banco.historico, banco.estabelecimentos, painel, banco.transacao, relogio, mensagens,
            registro);

    /** A conta do restaurante do João, com ele logado. */
    public final EstabelecimentoId restaurante = contaLogada("Restaurante do João", "João",
            "joao@restaurante.com.br", "senha-do-joao");

    public ItemId arroz;
    public ItemId feijao;
    public ItemId tomate;
    public ItemId oleo;
    public ItemId sal;
    public FornecedorId atacado;
    public FornecedorId hortifruti;
    public FuncionarioId maria;
    public FuncionarioId pedro;

    public Cenario comCatalogo() {
        EstabelecimentoId r = restaurante;
        arroz = cadastroDeItens.cadastrar(r, "Arroz agulhinha", Unidade.KG, "Grãos", "Despensa", dec("20"));
        feijao = cadastroDeItens.cadastrar(r, "Feijão carioca", Unidade.KG, "Grãos", "Despensa", dec("10"));
        tomate = cadastroDeItens.cadastrar(r, "Tomate", Unidade.CX, "Hortifruti", "Câmara fria", dec("10"));
        oleo = cadastroDeItens.cadastrar(r, "Óleo de soja", Unidade.L, "Mercearia", "Despensa", dec("6"));
        sal = cadastroDeItens.cadastrar(r, "Sal", Unidade.KG, "Mercearia", "Despensa", dec("2"));

        // cadastrados fora de ordem alfabética: a cotação tem que ordenar por nome
        hortifruti = cadastroDeFornecedores.cadastrar(r, "Hortifruti Silva", "(15) 99999-8888", null, null);
        atacado = cadastroDeFornecedores.cadastrar(r, "Atacado Bom Preço", "(15) 3222-1100", null, null);

        cadastroDeFornecedores.vincularItem(r, atacado, arroz, "ARR5", dec("5"));
        cadastroDeFornecedores.vincularItem(r, atacado, feijao, null, dec("1"));
        cadastroDeFornecedores.vincularItem(r, atacado, tomate, null, dec("4"));
        cadastroDeFornecedores.vincularItem(r, atacado, oleo, null, dec("1"));
        cadastroDeFornecedores.vincularItem(r, hortifruti, tomate, null, dec("1"));

        maria = cadastroDeFuncionarios.cadastrar(r, "Maria", "(15) 98888-7777");
        pedro = cadastroDeFuncionarios.cadastrar(r, "Pedro", "(15) 97777-6666");
        return this;
    }

    /** Uma segunda conta, de outro restaurante, com a Ana logada nela — para testar que um não vê o outro. */
    public EstabelecimentoId outroRestaurante() {
        return contaLogada("Bistrô da Ana", "Ana", "ana@bistro.com.br", "senha-da-ana");
    }

    private EstabelecimentoId contaLogada(String nomeDoRestaurante, String nome, String email, String senha) {
        EstabelecimentoId id = contas.criarConta(nomeDoRestaurante, FUSO, nome, email, senha);
        Usuario usuario = banco.usuarios.findByEmail(email).orElseThrow();
        sessao.entrar(id, Autor.usuario(usuario.id(), usuario.nome()));
        return id;
    }

    /** A sessão do teste: um usuário logado por restaurante, sem servidor web. */
    public static final class SessaoDeTeste implements SessaoAtual {
        private final Map<EstabelecimentoId, Autor> logados = new HashMap<>();

        public void entrar(EstabelecimentoId estabelecimento, Autor autor) {
            logados.put(estabelecimento, autor);
        }

        @Override
        public Autor autorNo(EstabelecimentoId estabelecimento) {
            Autor autor = logados.get(estabelecimento);
            if (autor == null) {
                throw new IllegalStateException("ninguém logado no restaurante " + estabelecimento);
            }
            return autor;
        }
    }

    /** As atividades do restaurante, da mais antiga para a mais recente — a ordem em que aconteceram. */
    public List<Atividade> atividadesEmOrdem(EstabelecimentoId estabelecimento) {
        List<Atividade> recentes = new ArrayList<>(banco.atividades.findRecentes(estabelecimento, Set.of(), 10_000, 0));
        Collections.reverse(recentes);
        return recentes;
    }

    /** O responsável abre, lança as quantidades direto e fecha. Item fora do mapa fica sem contagem. */
    public ContagemId contagemFechada(Map<ItemId, String> quantidades) {
        ContagemId id = contagem.abrir(restaurante, "João");
        quantidades.forEach((item, quantidade) -> contagem.registrar(restaurante, id, item, dec(quantidade)));
        contagem.fechar(restaurante, id);
        return id;
    }

    /** Monta e envia a rodada; devolve a cotação. */
    public CotacaoId rodadaEnviada(Map<ItemId, String> quantidades) {
        CotacaoId cotacao = rodada.preparar(restaurante, contagemFechada(quantidades), PRAZO).cotacao();
        rodada.enviar(restaurante, cotacao);
        return cotacao;
    }

    /** O fornecedor abre o link dele e envia o formulário, no horário atual do relógio. */
    public void fornecedorResponde(CotacaoId cotacao, FornecedorId fornecedor, PrecoInformado... precos) {
        paginaDeCotacao.responder(tokenDe(cotacao, fornecedor), List.of(precos));
    }

    public String tokenDe(CotacaoId cotacao, FornecedorId fornecedor) {
        return banco.cotacoes.findById(restaurante, cotacao).orElseThrow()
                .fornecedor(fornecedor).orElseThrow()
                .token().orElseThrow();
    }

    public static PrecoInformado preco(ItemId item, String preco) {
        return new PrecoInformado(item, dec(preco), false, null);
    }

    public static PrecoInformado naoTem(ItemId item) {
        return new PrecoInformado(item, null, true, null);
    }

    public static BigDecimal dec(String valor) {
        return new BigDecimal(valor);
    }

    /**
     * Codificador de mentira: o "hash" é reconhecível nos testes, mas nunca
     * igual à senha. Conta quantas vezes conferiu, para o teste de tempo do login.
     */
    public static final class CodificadorFalso implements CodificadorDeSenha {
        public int conferencias;

        @Override
        public String codificar(String senha) {
            return "hash(" + new StringBuilder(senha).reverse() + ")";
        }

        @Override
        public boolean confere(String senha, String hash) {
            conferencias++;
            return codificar(senha).equals(hash);
        }
    }

    /** Relógio que só anda quando o teste manda. */
    public static final class Relogio extends Clock {
        private Instant agora;

        Relogio(Instant inicio) {
            this.agora = inicio;
        }

        public void avancar(Duration duracao) {
            agora = agora.plus(duracao);
        }

        @Override
        public ZoneId getZone() {
            return FUSO;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}
