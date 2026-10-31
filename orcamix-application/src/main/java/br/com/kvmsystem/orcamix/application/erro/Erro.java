package br.com.kvmsystem.orcamix.application.erro;

/**
 * Catálogo dos erros que o usuário pode ver. Cada um tem um código curto para o
 * suporte, o que aconteceu e o que fazer — nunca um stacktrace.
 *
 * <p>Os erros FOR falam com o fornecedor que tem conta na plataforma.
 *
 * <p>Os erros LNK aparecem para quem entra por link (funcionário e fornecedor):
 * a mensagem fala com eles, não com o restaurante.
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
    FUNCIONARIO_NAO_ENCONTRADO("CAD-07", "Funcionário não encontrado.",
            "Atualize a lista de funcionários e tente de novo."),
    FUNCIONARIO_INATIVO("CAD-08", "Este funcionário está desativado.",
            "Reative o funcionário no cadastro antes de mandar uma lista para ele."),
    EMAIL_INVALIDO("CAD-09", "O e-mail não é válido.",
            "Confira se digitou certo, por exemplo joao@restaurante.com.br."),
    EMAIL_EM_USO("CAD-10", "Já existe uma conta com este e-mail.",
            "Entre com este e-mail ou use outro."),
    SENHA_FRACA("CAD-11", "A senha precisa ter pelo menos 8 caracteres.",
            "Escolha uma senha mais longa."),
    USUARIO_NAO_ENCONTRADO("CAD-12", "Usuário não encontrado.",
            "Confira o e-mail digitado."),
    ESTABELECIMENTO_NAO_ENCONTRADO("CAD-13", "Restaurante não encontrado.",
            "Saia e entre de novo no sistema."),
    NUMERO_INVALIDO("CAD-14", "Algum número não foi entendido.",
            "Use vírgula para os centavos, por exemplo 12,50, e escreva mil como 1000, sem ponto."),
    PLANILHA_ILEGIVEL("CAD-15", "Não foi possível ler a planilha.",
            "Envie em Excel (.xlsx) ou CSV. Se for .xls antigo, abra no Excel e salve como .xlsx."),
    PLANILHA_GRANDE("CAD-16", "A planilha é grande demais.",
            "Envie um arquivo de até 5 MB, ou divida em partes de até 500 produtos."),

    CONTA_DE_FORNECEDOR_NAO_ENCONTRADA("FOR-01", "Conta de fornecedor não encontrada.",
            "Confira o e-mail digitado ou fale com o suporte."),
    CONTA_DE_FORNECEDOR_INATIVA("FOR-02", "Esta conta de fornecedor está desativada.",
            "Fale com o suporte para reativar a conta."),
    CNPJ_INVALIDO("FOR-03", "O CNPJ não é válido.",
            "Digite os 14 números do CNPJ, sem pontos."),
    CNPJ_EM_USO("FOR-04", "Já existe uma conta de fornecedor com este CNPJ.",
            "Entre com a conta existente ou use outro CNPJ."),
    PRODUTO_FORA_DO_CATALOGO("FOR-05", "Este produto não está no seu catálogo.",
            "Publique o produto com preço antes de criar promoção para ele."),
    PRECO_PUBLICADO_INVALIDO("FOR-06", "O preço precisa ser maior que zero.",
            "Digite o preço por unidade, por exemplo 12,50."),
    PERIODO_DA_PROMOCAO_INVALIDO("FOR-07", "O período da promoção está invertido.",
            "A data final não pode ser antes da inicial."),
    PROMOCAO_NAO_ENCONTRADA("FOR-08", "Promoção não encontrada.",
            "Atualize a tela e tente de novo."),
    AREA_DE_ENTREGA_VAZIA("FOR-09", "A área de entrega precisa de pelo menos a cidade-base.",
            "Informe a cidade onde você fica e, se entregar fora, as outras cidades."),
    CIDADE_DO_RESTAURANTE_NAO_INFORMADA("FOR-10", "Este restaurante ainda não informou a cidade.",
            "Informe a cidade do restaurante nos ajustes para ver quem entrega aí."),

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
    LISTA_VAZIA("CNT-06", "A lista de contagem está vazia.",
            "Escolha pelo menos um item para o funcionário contar."),
    ITEM_EM_OUTRA_LISTA("CNT-07", "Alguns itens já estão na lista de outro funcionário.",
            "Tire esses itens da seleção: cada item é contado por uma pessoa só."),
    LISTA_NAO_ENCONTRADA("CNT-08", "Lista de contagem não encontrada.",
            "Atualize a tela da contagem e tente de novo."),
    LISTA_AGUARDANDO_REVISAO("CNT-09", "Há listas de contagem esperando sua revisão.",
            "Aceite as listas recebidas ou peça recontagem antes de fechar a contagem."),
    LISTA_NAO_RECEBIDA("CNT-10", "O funcionário ainda não enviou esta lista.",
            "Aguarde o envio ou fale com ele pelo WhatsApp."),
    LISTA_JA_ACEITA("CNT-11", "Esta lista já foi aceita.",
            "As quantidades dela já estão na contagem; corrija direto na contagem se precisar."),
    CONTAGEM_JA_COTADA("CNT-12", "Esta contagem já virou cotação.",
            "Cancele a cotação antes de reabrir a contagem."),
    CONTAGEM_ANTIGA("CNT-13", "Só a contagem mais recente pode ser reaberta.",
            "Abra uma contagem nova."),

    COTACAO_EM_ANDAMENTO("COT-01", "Já existe uma cotação em andamento.",
            "Gere os pedidos da cotação atual, ou cancele-a, antes de abrir outra."),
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
    COTACAO_CANCELADA("COT-10", "Esta cotação foi cancelada.",
            "Monte uma cotação nova a partir da contagem."),
    FORNECEDOR_FORA_DA_COTACAO("COT-11", "Este fornecedor não está nesta cotação.",
            "Atualize a tela da cotação e tente de novo."),

    LINK_INVALIDO("LNK-01", "Este link não é válido.",
            "Confira se o link está completo ou peça um novo pelo WhatsApp."),
    LINK_ENCERRADO("LNK-02", "Este link já foi encerrado.",
            "Fale com o restaurante pelo WhatsApp se precisar mudar alguma coisa."),
    PRAZO_ENCERRADO("LNK-03", "O prazo desta cotação terminou.",
            "Fale com o restaurante pelo WhatsApp se ainda quiser mandar seus preços."),
    PRECO_INVALIDO("LNK-04", "Algum preço está vazio ou zerado.",
            "Preencha o preço dos itens que você tem, ou marque \"não tenho\"."),
    NUMERO_ILEGIVEL("LNK-05", "Algum número não foi entendido.",
            "Use vírgula para os centavos, por exemplo 12,50, e escreva mil como 1000, sem ponto."),

    NENHUM_ITEM_ESCOLHIDO("PED-01", "Nenhum item tem fornecedor escolhido.",
            "Aguarde as respostas ou escolha os fornecedores no painel."),
    PEDIDO_NAO_ENCONTRADO("PED-02", "Pedido não encontrado.",
            "Volte para a lista de pedidos e tente de novo."),
    PEDIDO_JA_ENVIADO("PED-03", "Este pedido já foi enviado.",
            "Confira a conversa com o fornecedor no WhatsApp."),

    COBRANCA_INDISPONIVEL("PAG-01", "Não foi possível iniciar o pagamento agora.",
            "Tente de novo em alguns minutos. Se o problema continuar, fale com o suporte."),
    ASSINATURA_NAO_ENCONTRADA("PAG-02", "Assinatura não encontrada.",
            "Confira o e-mail da conta ou fale com o suporte."),
    PLANO_INVALIDO("PAG-03", "O plano escolhido não é válido.",
            "Escolha mensal ou anual e tente de novo."),
    PAGAMENTO_NAO_CONFIRMADO("PAG-04", "Ainda não recebemos a confirmação do pagamento.",
            "Se você já concluiu no Mercado Pago, aguarde alguns minutos e atualize esta página. "
                    + "Se não concluiu, fale com o suporte para receber um novo link."),
    ASSINATURA_PAUSADA("PAG-05", "Sua assinatura está pausada.",
            "Regularize o pagamento no Mercado Pago ou fale com o suporte. Seus dados não foram apagados."),
    ASSINATURA_CANCELADA("PAG-06", "Sua assinatura foi cancelada.",
            "Para voltar a usar o OrçaFood, fale com o suporte. Seus dados não foram apagados.");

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
