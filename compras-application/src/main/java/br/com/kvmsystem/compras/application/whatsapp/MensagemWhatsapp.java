package br.com.kvmsystem.compras.application.whatsapp;

import br.com.kvmsystem.compras.domain.Validacoes;
import br.com.kvmsystem.compras.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.compras.domain.item.Item;
import br.com.kvmsystem.compras.domain.item.ItemId;
import br.com.kvmsystem.compras.domain.pedido.PedidoItem;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Monta as mensagens que o usuário envia pelo próprio WhatsApp, como link
 * {@code wa.me} pré-preenchido: ele confere e clica em enviar. Nada de API não
 * oficial.
 *
 * <p>As mensagens não levam preço nem total: os números ficam com o restaurante.
 */
public final class MensagemWhatsapp {

    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter PRAZO = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm", PT_BR);

    private final String nomeEstabelecimento;
    private final ZoneId fuso;

    public MensagemWhatsapp(String nomeEstabelecimento, ZoneId fuso) {
        this.nomeEstabelecimento = Validacoes.exigirTexto(nomeEstabelecimento, "nomeEstabelecimento");
        this.fuso = fuso;
    }

    public String convite(Fornecedor fornecedor, URI linkCotacao, int quantidadeItens, Instant prazoLimite) {
        return """
                Olá, %s! Aqui é do %s.
                Segue o link da nossa cotação desta semana (%s):
                %s
                É só abrir, preencher os preços e enviar. Prazo: %s."""
                .formatted(fornecedor.nome(), nomeEstabelecimento,
                        quantidadeItens == 1 ? "1 item" : quantidadeItens + " itens",
                        linkCotacao, PRAZO.format(prazoLimite.atZone(fuso)));
    }

    public String pedido(Fornecedor fornecedor, List<PedidoItem> itensDoPedido, Map<ItemId, Item> itens) {
        StringBuilder texto = new StringBuilder()
                .append("Olá, ").append(fornecedor.nome()).append("! Aqui é do ").append(nomeEstabelecimento).append('.')
                .append("\nSegue nosso pedido:");
        for (PedidoItem linha : itensDoPedido) {
            Item item = itens.get(linha.item());
            texto.append("\n• ").append(quantidade(linha.quantidade())).append(' ')
                    .append(item.unidade().sigla()).append(' ').append(item.descricao());
        }
        texto.append("\nPode confirmar, por favor?");
        return texto.toString();
    }

    /** Link {@code https://wa.me/<número>?text=<mensagem>}. O número vai sem o "+". */
    public static URI link(String telefoneE164, String texto) {
        String numero = telefoneE164.startsWith("+") ? telefoneE164.substring(1) : telefoneE164;
        String mensagem = URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
        return URI.create("https://wa.me/" + numero + "?text=" + mensagem);
    }

    /** "10", "2,5" — sem zeros sobrando e com vírgula. */
    static String quantidade(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
