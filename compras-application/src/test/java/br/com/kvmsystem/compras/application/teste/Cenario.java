package br.com.kvmsystem.compras.application.teste;

import br.com.kvmsystem.compras.application.cadastro.CadastroDeFornecedores;
import br.com.kvmsystem.compras.application.cadastro.CadastroDeItens;
import br.com.kvmsystem.compras.application.contagem.ContagemDeEstoque;
import br.com.kvmsystem.compras.application.cotacao.PainelDeComparacao;
import br.com.kvmsystem.compras.application.cotacao.RodadaDeCotacao;
import br.com.kvmsystem.compras.application.pedido.FechamentoDePedidos;
import br.com.kvmsystem.compras.application.whatsapp.MensagemWhatsapp;
import br.com.kvmsystem.compras.domain.contagem.ContagemId;
import br.com.kvmsystem.compras.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.item.Unidade;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;

/**
 * Monta todos os casos de uso sobre o banco em memória, o Relay falso e um
 * relógio que o teste avança.
 *
 * <p>Catálogo padrão ({@link #comCatalogo()}):
 * <pre>
 *   item     unidade  consumo   Atacado Bom Preço   Hortifruti Silva
 *   arroz    kg       20        saco de 5           —
 *   feijão   kg       10        avulso              —
 *   tomate   cx       10        de 4 em 4           avulso
 *   óleo     L        6         avulso              —
 *   sal      kg       2         —                   —
 * </pre>
 */
public final class Cenario {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** Domingo, 11/10/2026, 18h — hora da contagem. */
    public static final Instant DOMINGO = ZonedDateTime.of(2026, 10, 11, 18, 0, 0, 0, FUSO).toInstant();
    /** Terça, 13/10/2026, 18h — prazo da cotação. */
    public static final Instant PRAZO = ZonedDateTime.of(2026, 10, 13, 18, 0, 0, 0, FUSO).toInstant();

    public final BancoEmMemoria banco = new BancoEmMemoria();
    public final RelayFalso relay = new RelayFalso();
    public final Relogio relogio = new Relogio(DOMINGO);
    public final MensagemWhatsapp mensagens = new MensagemWhatsapp("Restaurante do João", FUSO);

    public final CadastroDeItens cadastroDeItens = new CadastroDeItens(banco.itens, banco.transacao);
    public final CadastroDeFornecedores cadastroDeFornecedores =
            new CadastroDeFornecedores(banco.fornecedores, banco.itens, banco.catalogo, banco.transacao);
    public final ContagemDeEstoque contagem =
            new ContagemDeEstoque(banco.contagens, banco.itens, banco.transacao, relogio);
    public final RodadaDeCotacao rodada = new RodadaDeCotacao(banco.contagens, banco.itens, banco.fornecedores,
            banco.catalogo, banco.cotacoes, relay, banco.transacao, relogio, mensagens);
    public final PainelDeComparacao painel = new PainelDeComparacao(banco.cotacoes, banco.itens, banco.fornecedores,
            banco.historico, banco.transacao);
    public final FechamentoDePedidos fechamento = new FechamentoDePedidos(banco.cotacoes, banco.pedidos, banco.itens,
            banco.fornecedores, banco.historico, painel, relay, banco.transacao, relogio, mensagens);

    public ItemId arroz;
    public ItemId feijao;
    public ItemId tomate;
    public ItemId oleo;
    public ItemId sal;
    public FornecedorId atacado;
    public FornecedorId hortifruti;

    public Cenario comCatalogo() {
        arroz = cadastroDeItens.cadastrar("Arroz agulhinha", Unidade.KG, "Grãos", "Despensa", dec("20"));
        feijao = cadastroDeItens.cadastrar("Feijão carioca", Unidade.KG, "Grãos", "Despensa", dec("10"));
        tomate = cadastroDeItens.cadastrar("Tomate", Unidade.CX, "Hortifruti", "Câmara fria", dec("10"));
        oleo = cadastroDeItens.cadastrar("Óleo de soja", Unidade.L, "Mercearia", "Despensa", dec("6"));
        sal = cadastroDeItens.cadastrar("Sal", Unidade.KG, "Mercearia", "Despensa", dec("2"));

        // cadastrados fora de ordem alfabética: a cotação tem que ordenar por nome
        hortifruti = cadastroDeFornecedores.cadastrar("Hortifruti Silva", "(15) 99999-8888", null, null);
        atacado = cadastroDeFornecedores.cadastrar("Atacado Bom Preço", "(15) 3222-1100", null, null);

        cadastroDeFornecedores.vincularItem(atacado, arroz, "ARR5", dec("5"));
        cadastroDeFornecedores.vincularItem(atacado, feijao, null, dec("1"));
        cadastroDeFornecedores.vincularItem(atacado, tomate, null, dec("4"));
        cadastroDeFornecedores.vincularItem(atacado, oleo, null, dec("1"));
        cadastroDeFornecedores.vincularItem(hortifruti, tomate, null, dec("1"));
        return this;
    }

    /** Abre, lança as quantidades e fecha. Item fora do mapa fica sem contagem. */
    public ContagemId contagemFechada(Map<ItemId, String> quantidades) {
        ContagemId id = contagem.abrir("João");
        quantidades.forEach((item, quantidade) -> contagem.registrar(id, item, dec(quantidade)));
        contagem.fechar(id);
        return id;
    }

    public static BigDecimal dec(String valor) {
        return new BigDecimal(valor);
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
