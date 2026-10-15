package br.com.kvmsystem.orcamix.domain.auditoria;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * O que aconteceu. O nome da constante é gravado no banco: renomear exige
 * migration que atualize as linhas antigas.
 */
public enum TipoDeAtividade {

    ENTRADA(CategoriaDeAtividade.ACESSO, "Entrou no sistema"),
    HISTORICO_EXPORTADO(CategoriaDeAtividade.ACESSO, "Baixou o histórico"),

    ITEM_CADASTRADO(CategoriaDeAtividade.CADASTRO, "Cadastrou item"),
    ITENS_IMPORTADOS(CategoriaDeAtividade.CADASTRO, "Cadastrou itens colados da planilha"),
    ITEM_ALTERADO(CategoriaDeAtividade.CADASTRO, "Alterou item"),
    ITEM_DESATIVADO(CategoriaDeAtividade.CADASTRO, "Desativou item"),
    ITEM_REATIVADO(CategoriaDeAtividade.CADASTRO, "Reativou item"),
    FORNECEDOR_CADASTRADO(CategoriaDeAtividade.CADASTRO, "Cadastrou fornecedor"),
    FORNECEDOR_ALTERADO(CategoriaDeAtividade.CADASTRO, "Alterou fornecedor"),
    FORNECEDOR_DESATIVADO(CategoriaDeAtividade.CADASTRO, "Desativou fornecedor"),
    FORNECEDOR_REATIVADO(CategoriaDeAtividade.CADASTRO, "Reativou fornecedor"),
    ITEM_VINCULADO(CategoriaDeAtividade.CADASTRO, "Vinculou item ao fornecedor"),
    ITEM_DESVINCULADO(CategoriaDeAtividade.CADASTRO, "Desvinculou item do fornecedor"),
    FUNCIONARIO_CADASTRADO(CategoriaDeAtividade.CADASTRO, "Cadastrou funcionário"),
    FUNCIONARIO_ALTERADO(CategoriaDeAtividade.CADASTRO, "Alterou funcionário"),
    FUNCIONARIO_DESATIVADO(CategoriaDeAtividade.CADASTRO, "Desativou funcionário"),
    FUNCIONARIO_REATIVADO(CategoriaDeAtividade.CADASTRO, "Reativou funcionário"),

    CONTAGEM_ABERTA(CategoriaDeAtividade.CONTAGEM, "Abriu a contagem"),
    QUANTIDADE_REGISTRADA(CategoriaDeAtividade.CONTAGEM, "Lançou quantidade"),
    QUANTIDADE_LIMPA(CategoriaDeAtividade.CONTAGEM, "Limpou quantidade"),
    LISTA_CRIADA(CategoriaDeAtividade.CONTAGEM, "Criou lista para funcionário"),
    LISTA_RECEBIDA(CategoriaDeAtividade.CONTAGEM, "Enviou a contagem pelo link"),
    LISTA_ACEITA(CategoriaDeAtividade.CONTAGEM, "Aceitou lista"),
    RECONTAGEM_PEDIDA(CategoriaDeAtividade.CONTAGEM, "Pediu recontagem"),
    CONTAGEM_FECHADA(CategoriaDeAtividade.CONTAGEM, "Fechou a contagem"),
    CONTAGEM_REABERTA(CategoriaDeAtividade.CONTAGEM, "Reabriu a contagem"),

    COTACAO_PREPARADA(CategoriaDeAtividade.COTACAO, "Montou a cotação"),
    COTACAO_ENVIADA(CategoriaDeAtividade.COTACAO, "Gerou os links da cotação"),
    COTACAO_RESPONDIDA(CategoriaDeAtividade.COTACAO, "Respondeu a cotação pelo link"),
    ESCOLHA_TROCADA(CategoriaDeAtividade.COTACAO, "Trocou o fornecedor de um item"),
    TROCA_DESFEITA(CategoriaDeAtividade.COTACAO, "Voltou um item para a sugestão"),
    PRECOS_LANCADOS(CategoriaDeAtividade.COTACAO, "Lançou os preços de um fornecedor"),
    PRAZO_PRORROGADO(CategoriaDeAtividade.COTACAO, "Mudou o prazo da cotação"),
    COTACAO_CANCELADA(CategoriaDeAtividade.COTACAO, "Cancelou a cotação"),

    PEDIDOS_GERADOS(CategoriaDeAtividade.PEDIDO, "Gerou os pedidos"),
    PEDIDO_ENVIADO(CategoriaDeAtividade.PEDIDO, "Marcou pedido como enviado");

    private final CategoriaDeAtividade categoria;
    private final String descricao;

    TipoDeAtividade(CategoriaDeAtividade categoria, String descricao) {
        this.categoria = categoria;
        this.descricao = descricao;
    }

    public CategoriaDeAtividade categoria() {
        return categoria;
    }

    public String descricao() {
        return descricao;
    }

    public static Set<TipoDeAtividade> da(CategoriaDeAtividade categoria) {
        return Arrays.stream(values())
                .filter(tipo -> tipo.categoria == categoria)
                .collect(Collectors.toUnmodifiableSet());
    }
}
