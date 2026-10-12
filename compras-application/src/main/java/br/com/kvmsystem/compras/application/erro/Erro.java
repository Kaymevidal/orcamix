package br.com.kvmsystem.compras.application.erro;

/**
 * Catálogo dos erros que o usuário pode ver. Cada um tem um código curto para o
 * suporte, o que aconteceu e o que fazer — nunca um stacktrace.
 */
public enum Erro {

    DADOS_INVALIDOS("CAD-01", "Algum campo está inválido.",
            "Confira os dados digitados e tente de novo."),
    TELEFONE_INVALIDO("CAD-02", "O telefone do WhatsApp não é válido.",
            "Digite com DDD, por exemplo (15) 99999-8888."),
    ITEM_NAO_ENCONTRADO("CAD-03", "Item não encontrado.",
            "Atualize a lista de itens e tente de novo."),
    ITEM_INATIVO("CAD-04", "Este item está desativado.",
            "Reative o item no cadastro antes de usá-lo."),
    FORNECEDOR_NAO_ENCONTRADO("CAD-05", "Fornecedor não encontrado.",
            "Atualize a lista de fornecedores e tente de novo."),
    FORNECEDOR_INATIVO("CAD-06", "Este fornecedor está desativado.",
            "Reative o fornecedor no cadastro antes de usá-lo."),

    CONTAGEM_JA_ABERTA("CNT-01", "Já existe uma contagem aberta.",
            "Continue a contagem aberta ou feche-a antes de começar outra."),
    CONTAGEM_NAO_ENCONTRADA("CNT-02", "Contagem não encontrada.",
            "Volte para a tela inicial e abra a contagem de novo."),
    CONTAGEM_FECHADA("CNT-03", "Esta contagem já foi fechada.",
            "Abra uma nova contagem para lançar quantidades."),
    CONTAGEM_AINDA_ABERTA("CNT-04", "A contagem ainda está aberta.",
            "Feche a contagem antes de gerar a cotação."),
    QUANTIDADE_INVALIDA("CNT-05", "A quantidade não pode ser negativa.",
            "Digite zero se não houver nada do item no estoque."),

    COTACAO_EM_ANDAMENTO("COT-01", "Já existe uma cotação em andamento.",
            "Gere os pedidos da cotação atual antes de abrir outra."),
    NADA_A_COTAR("COT-02", "Nenhum item precisa ser comprado nesta contagem.",
            "Confira a contagem e o consumo semanal dos itens."),
    ITENS_SEM_FORNECEDOR("COT-03", "Nenhum dos itens a comprar tem fornecedor cadastrado.",
            "Vincule os itens aos fornecedores no cadastro e gere a cotação de novo."),
    COTACAO_NAO_ENCONTRADA("COT-04", "Cotação não encontrada.",
            "Volte para a tela inicial e abra a cotação de novo."),
    COTACAO_JA_ENVIADA("COT-05", "Esta cotação já foi enviada aos fornecedores.",
            "Use \"Reenviar links\" se algum fornecedor não recebeu."),
    COTACAO_NAO_ENVIADA("COT-06", "Esta cotação ainda não foi enviada.",
            "Envie a cotação antes de reenviar os links."),
    COTACAO_FECHADA("COT-07", "Esta cotação já foi fechada e virou pedido.",
            "Abra uma nova contagem para a próxima rodada."),
    PRAZO_INVALIDO("COT-08", "O prazo da cotação já passou.",
            "Escolha um prazo depois de agora."),
    TROCA_INVALIDA("COT-09", "Este fornecedor não tem preço para o item.",
            "Escolha um fornecedor que cotou o item ou que já vendeu para você antes."),

    RELAY_INDISPONIVEL("REL-01", "Não foi possível falar com o servidor de cotação.",
            "Verifique a internet e tente de novo. Contagem, cálculo e pedido manual continuam funcionando."),

    NENHUM_ITEM_ESCOLHIDO("PED-01", "Nenhum item tem fornecedor escolhido.",
            "Aguarde as respostas ou escolha os fornecedores no painel."),
    PEDIDO_NAO_ENCONTRADO("PED-02", "Pedido não encontrado.",
            "Volte para a lista de pedidos e tente de novo."),
    PEDIDO_JA_ENVIADO("PED-03", "Este pedido já foi enviado.",
            "Confira a conversa com o fornecedor no WhatsApp.");

    private final String codigo;
    private final String mensagem;
    private final String comoResolver;

    Erro(String codigo, String mensagem, String comoResolver) {
        this.codigo = codigo;
        this.mensagem = mensagem;
        this.comoResolver = comoResolver;
    }

    public String codigo() {
        return codigo;
    }

    public String mensagem() {
        return mensagem;
    }

    public String comoResolver() {
        return comoResolver;
    }
}
