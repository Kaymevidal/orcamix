package br.com.kvmsystem.orcamix.domain.cotacao;

import br.com.kvmsystem.orcamix.domain.comparacao.OfertaItem;
import br.com.kvmsystem.orcamix.domain.contagem.ContagemId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.ItemId;
import br.com.kvmsystem.orcamix.domain.necessidade.Necessidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * A rodada de cotação da semana, agrupada por fornecedor: cada um recebe um
 * link único com só os itens que vende.
 *
 * <p>Guarda também as trocas que o usuário fez no painel, para que sobrevivam
 * a fechar e abrir o programa.
 */
public final class Cotacao {

    private final CotacaoId id;
    private final ContagemId contagem;
    private final Instant dataAbertura;
    private Instant prazoLimite;
    private StatusCotacao status;
    private final Map<FornecedorId, CotacaoFornecedor> fornecedores;
    private final Map<ItemId, FornecedorId> escolhasManuais;

    /** Reconstrói uma cotação existente. */
    public Cotacao(CotacaoId id, ContagemId contagem, Instant dataAbertura, Instant prazoLimite,
                   StatusCotacao status, List<CotacaoFornecedor> fornecedores,
                   Map<ItemId, FornecedorId> escolhasManuais) {
        this.id = Objects.requireNonNull(id, "id é obrigatório");
        this.contagem = Objects.requireNonNull(contagem, "contagem é obrigatória");
        this.dataAbertura = Objects.requireNonNull(dataAbertura, "dataAbertura é obrigatória");
        this.prazoLimite = Objects.requireNonNull(prazoLimite, "prazoLimite é obrigatório");
        if (!prazoLimite.isAfter(dataAbertura)) {
            throw new IllegalArgumentException("prazoLimite deve ser depois da abertura");
        }
        this.status = Objects.requireNonNull(status, "status é obrigatório");
        if (fornecedores.isEmpty()) {
            throw new IllegalArgumentException("cotação sem fornecedores");
        }
        this.fornecedores = new LinkedHashMap<>();
        for (CotacaoFornecedor parte : fornecedores) {
            if (this.fornecedores.put(parte.fornecedor(), parte) != null) {
                throw new IllegalArgumentException("fornecedor " + parte.fornecedor() + " repetido na cotação");
            }
        }
        this.escolhasManuais = new LinkedHashMap<>(escolhasManuais);
    }

    /**
     * Monta a rodada: cada item a comprar vai para todos os fornecedores ativos
     * que o vendem, com a quantidade subindo até a embalagem de cada um.
     *
     * @param catalogo os vínculos fornecedor-item dos fornecedores ativos. A ordem
     *                 dos fornecedores aqui é a ordem da cotação e o último critério de desempate
     */
    public static MontagemCotacao montar(ContagemId contagem, List<Necessidade> necessidades,
                                         List<FornecedorItem> catalogo, Instant agora, Instant prazoLimite) {
        Map<FornecedorId, List<CotacaoItem>> porFornecedor = new LinkedHashMap<>();
        catalogo.forEach(vinculo -> porFornecedor.putIfAbsent(vinculo.fornecedor(), new ArrayList<>()));
        List<Item> semFornecedor = new ArrayList<>();

        for (Necessidade necessidade : necessidades) {
            List<FornecedorItem> quemVende = catalogo.stream()
                    .filter(vinculo -> vinculo.item().equals(necessidade.item().id()))
                    .toList();
            if (quemVende.isEmpty()) {
                semFornecedor.add(necessidade.item());
                continue;
            }
            for (FornecedorItem vinculo : quemVende) {
                BigDecimal quantidade = vinculo.quantidadeParaPedir(necessidade.quantidade());
                porFornecedor.get(vinculo.fornecedor()).add(CotacaoItem.novo(necessidade.item().id(), quantidade));
            }
        }

        List<CotacaoFornecedor> partes = porFornecedor.entrySet().stream()
                .filter(entrada -> !entrada.getValue().isEmpty())
                .map(entrada -> CotacaoFornecedor.novo(entrada.getKey(), entrada.getValue()))
                .toList();
        Optional<Cotacao> cotacao = partes.isEmpty()
                ? Optional.empty()
                : Optional.of(new Cotacao(CotacaoId.novo(), contagem, agora, prazoLimite,
                        StatusCotacao.RASCUNHO, partes, Map.of()));
        return new MontagemCotacao(cotacao, semFornecedor);
    }

    /** Os links foram gerados: cada fornecedor ganhou seu token. */
    public void registrarEnvio(Map<FornecedorId, String> tokens) {
        if (status != StatusCotacao.RASCUNHO) {
            throw new IllegalStateException("cotação " + id + " já foi enviada");
        }
        for (CotacaoFornecedor parte : fornecedores.values()) {
            String token = tokens.get(parte.fornecedor());
            if (token == null) {
                throw new IllegalArgumentException("falta o token do fornecedor " + parte.fornecedor());
            }
            parte.definirToken(token);
        }
        status = StatusCotacao.ENVIADA;
    }

    /**
     * Grava a resposta de um fornecedor. Se ele responder de novo, a resposta
     * nova substitui a anterior nos itens que vierem. Depois do prazo, não aceita.
     */
    public void registrarResposta(FornecedorId fornecedor, List<RespostaItem> respostas, Instant respondidaEm) {
        if (!recebendoRespostas(respondidaEm)) {
            throw new IllegalStateException("cotação " + id + " não está recebendo respostas (" + status
                    + ", prazo " + prazoLimite + ")");
        }
        parte(fornecedor).registrarResposta(respostas, respondidaEm);
        status = StatusCotacao.PARCIAL;
    }

    /**
     * O fornecedor respondeu por fora — pelo WhatsApp, por telefone — e o
     * restaurante lança os preços por ele. Vale com a cotação ainda em rascunho
     * (cotação feita sem link) e depois do prazo, que só fecha o link.
     */
    public void lancarResposta(FornecedorId fornecedor, List<RespostaItem> respostas, Instant lancadaEm) {
        exigirEmAndamento();
        parte(fornecedor).registrarResposta(respostas, lancadaEm);
        if (status == StatusCotacao.ENVIADA) {
            status = StatusCotacao.PARCIAL;
        }
    }

    /** Muda o prazo: os links voltam a aceitar resposta até o novo prazo. */
    public void prorrogar(Instant novoPrazo, Instant agora) {
        exigirEmAndamento();
        Objects.requireNonNull(novoPrazo, "novoPrazo é obrigatório");
        if (!novoPrazo.isAfter(agora) || !novoPrazo.isAfter(dataAbertura)) {
            throw new IllegalArgumentException("o novo prazo precisa ser depois de agora: " + novoPrazo);
        }
        prazoLimite = novoPrazo;
    }

    /** Desiste da rodada sem pedido: ninguém respondeu, a contagem estava errada, mudou o plano. */
    public void cancelar() {
        exigirEmAndamento();
        status = StatusCotacao.CANCELADA;
    }

    /** Se o link do fornecedor aceita resposta neste momento: enviada, em andamento e dentro do prazo. */
    public boolean recebendoRespostas(Instant agora) {
        return (status == StatusCotacao.ENVIADA || status == StatusCotacao.PARCIAL) && !agora.isAfter(prazoLimite);
    }

    /** O usuário escolheu este fornecedor para o item, por cima da sugestão. */
    public void escolherFornecedor(ItemId item, FornecedorId fornecedor) {
        exigirEmAndamento();
        if (parte(fornecedor).item(item).isEmpty()) {
            throw new IllegalArgumentException("item " + item + " não foi cotado com o fornecedor " + fornecedor);
        }
        escolhasManuais.put(item, fornecedor);
    }

    public void desfazerEscolha(ItemId item) {
        exigirEmAndamento();
        escolhasManuais.remove(item);
    }

    /** Pedidos gerados. Pode fechar mesmo sem ter enviado: é o pedido manual, sem internet. */
    public void fechar() {
        exigirEmAndamento();
        status = StatusCotacao.FECHADA;
    }

    private void exigirEmAndamento() {
        if (!status.emAndamento()) {
            throw new IllegalStateException("cotação " + id + " não está em andamento (" + status + ")");
        }
    }

    private CotacaoFornecedor parte(FornecedorId fornecedor) {
        CotacaoFornecedor parte = fornecedores.get(fornecedor);
        if (parte == null) {
            throw new IllegalArgumentException("fornecedor " + fornecedor + " não está na cotação " + id);
        }
        return parte;
    }

    /**
     * As ofertas da rodada para a comparação de preços: item por item, na ordem
     * dos fornecedores. Quem não respondeu entra com o último preço praticado.
     */
    public List<OfertaItem> ofertas(BiFunction<ItemId, FornecedorId, Optional<BigDecimal>> ultimoPrecoPraticado) {
        List<OfertaItem> ofertas = new ArrayList<>();
        for (ItemId item : itens()) {
            for (CotacaoFornecedor parte : fornecedores.values()) {
                parte.item(item).ifPresent(cotacaoItem -> ofertas.add(cotacaoItem.comoOferta(
                        parte.fornecedor(), ultimoPrecoPraticado.apply(item, parte.fornecedor()))));
            }
        }
        return ofertas;
    }

    /** Todos os itens da rodada, sem repetição. */
    public List<ItemId> itens() {
        Set<ItemId> itens = new LinkedHashSet<>();
        fornecedores.values().forEach(parte -> parte.itens().forEach(item -> itens.add(item.item())));
        return List.copyOf(itens);
    }

    public int quantidadeQueResponderam() {
        return (int) fornecedores.values().stream().filter(CotacaoFornecedor::respondeu).count();
    }

    public CotacaoId id() {
        return id;
    }

    public ContagemId contagem() {
        return contagem;
    }

    public Instant dataAbertura() {
        return dataAbertura;
    }

    public Instant prazoLimite() {
        return prazoLimite;
    }

    public StatusCotacao status() {
        return status;
    }

    public List<CotacaoFornecedor> fornecedores() {
        return List.copyOf(fornecedores.values());
    }

    public Optional<CotacaoFornecedor> fornecedor(FornecedorId fornecedor) {
        return Optional.ofNullable(fornecedores.get(fornecedor));
    }

    /** A parte do fornecedor dono deste link. */
    public Optional<CotacaoFornecedor> fornecedorPorToken(String token) {
        return fornecedores.values().stream()
                .filter(parte -> parte.token().filter(token::equals).isPresent())
                .findFirst();
    }

    public Map<ItemId, FornecedorId> escolhasManuais() {
        return Collections.unmodifiableMap(escolhasManuais);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Cotacao outra && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
