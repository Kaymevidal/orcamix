-- OrçaMix · V1 · schema inicial
--
-- O banco garante sozinho o que a aplicação já valida, para que um erro de
-- código nunca vire dado errado:
--
--   1. Todo dado do restaurante carrega estabelecimento_id, e toda referência
--      entre tabelas é composta, começando por ele. Uma linha não aponta para
--      dado de outro restaurante, nem por engano, nem por SQL escrito à mão.
--      (A tabela estabelecimento é o próprio restaurante: o id dela é o tenant.)
--   2. Item, fornecedor e funcionário nunca são apagados: um gatilho barra o
--      DELETE. Saem de uso com ativo = false.
--   3. Dinheiro e quantidade são numeric, nunca ponto flutuante. Sem precisão
--      fixa, para o banco devolver exatamente o BigDecimal que recebeu.
--   4. Um restaurante tem no máximo uma contagem aberta e uma cotação em andamento.
--   5. O token de um link público é único no sistema inteiro.
--
-- Colunas "ordem" (identity) e "posicao" guardam a ordem em que o domínio
-- criou as coisas, para a leitura devolver a mesma sequência que foi gravada.

create table estabelecimento (
    id        uuid        primary key,
    nome      text        not null check (btrim(nome) <> ''),
    fuso      text        not null check (btrim(fuso) <> ''),
    criado_em timestamptz not null default now()
);

create table usuario (
    id                 uuid        primary key,
    estabelecimento_id uuid        not null references estabelecimento (id),
    nome               text        not null check (btrim(nome) <> ''),
    email              text        not null check (btrim(email) <> '' and email = lower(email)),
    senha_hash         text        not null check (senha_hash <> ''),
    ativo              boolean     not null,
    criado_em          timestamptz not null default now(),
    constraint usuario_email_unico unique (email)
);
create index usuario_por_estabelecimento on usuario (estabelecimento_id);

create table item (
    ordem              bigint  generated always as identity,
    id                 uuid    primary key,
    estabelecimento_id uuid    not null references estabelecimento (id),
    descricao          text    not null check (btrim(descricao) <> ''),
    unidade            text    not null check (unidade in ('KG', 'UN', 'CX', 'L', 'MACO')),
    categoria          text,
    local_estoque      text,
    consumo_semanal    numeric not null check (consumo_semanal >= 0),
    ativo              boolean not null,
    constraint item_do_restaurante unique (estabelecimento_id, id)
);
create index item_por_ordem on item (estabelecimento_id, ordem);

create table fornecedor (
    ordem              bigint  generated always as identity,
    id                 uuid    primary key,
    estabelecimento_id uuid    not null references estabelecimento (id),
    nome               text    not null check (btrim(nome) <> ''),
    telefone_whatsapp  text    not null check (telefone_whatsapp ~ '^\+[1-9][0-9]{7,14}$'),
    email              text,
    observacoes        text,
    ativo              boolean not null,
    constraint fornecedor_do_restaurante unique (estabelecimento_id, id)
);
create index fornecedor_por_ordem on fornecedor (estabelecimento_id, ordem);

create table funcionario (
    ordem              bigint  generated always as identity,
    id                 uuid    primary key,
    estabelecimento_id uuid    not null references estabelecimento (id),
    nome               text    not null check (btrim(nome) <> ''),
    telefone_whatsapp  text    not null check (telefone_whatsapp ~ '^\+[1-9][0-9]{7,14}$'),
    ativo              boolean not null,
    constraint funcionario_do_restaurante unique (estabelecimento_id, id)
);
create index funcionario_por_ordem on funcionario (estabelecimento_id, ordem);

-- Regra 2: nada de DELETE em item, fornecedor e funcionário.
create function impedir_exclusao() returns trigger
    language plpgsql as
$$
begin
    raise exception 'registro de % nunca é apagado: desative-o (ativo = false)', tg_table_name
        using errcode = 'restrict_violation';
end;
$$;

create trigger item_nunca_apagado
    before delete on item
    for each row execute function impedir_exclusao();
create trigger fornecedor_nunca_apagado
    before delete on fornecedor
    for each row execute function impedir_exclusao();
create trigger funcionario_nunca_apagado
    before delete on funcionario
    for each row execute function impedir_exclusao();

-- Quem vende o quê. Este vínculo pode ser apagado: nada o referencia.
create table fornecedor_item (
    ordem                bigint  generated always as identity,
    estabelecimento_id   uuid    not null,
    fornecedor_id        uuid    not null,
    item_id              uuid    not null,
    codigo_no_fornecedor text,
    embalagem_minima     numeric not null check (embalagem_minima > 0),
    primary key (estabelecimento_id, fornecedor_id, item_id),
    foreign key (estabelecimento_id, fornecedor_id) references fornecedor (estabelecimento_id, id),
    foreign key (estabelecimento_id, item_id) references item (estabelecimento_id, id)
);

-- Contagem de estoque.
create table contagem (
    ordem              bigint generated always as identity,
    id                 uuid   primary key,
    estabelecimento_id uuid   not null references estabelecimento (id),
    data               date   not null,
    responsavel        text,
    status             text   not null check (status in ('ABERTA', 'FECHADA')),
    constraint contagem_do_restaurante unique (estabelecimento_id, id)
);
-- Regra 4.
create unique index contagem_uma_aberta on contagem (estabelecimento_id) where status = 'ABERTA';

create table contagem_quantidade (
    estabelecimento_id uuid    not null,
    contagem_id        uuid    not null,
    item_id            uuid    not null,
    posicao            integer not null,
    quantidade         numeric not null check (quantidade >= 0),
    primary key (estabelecimento_id, contagem_id, item_id),
    foreign key (estabelecimento_id, contagem_id) references contagem (estabelecimento_id, id),
    foreign key (estabelecimento_id, item_id) references item (estabelecimento_id, id)
);

-- A lista que um funcionário recebe. O token é o link; o link vale para um envio.
create table contagem_lista (
    estabelecimento_id uuid        not null,
    id                 uuid        primary key,
    contagem_id        uuid        not null,
    funcionario_id     uuid        not null,
    token              text        not null,
    status             text        not null check (status in ('ENVIADA', 'RECEBIDA', 'ACEITA')),
    recebida_em        timestamptz,
    posicao            integer     not null,
    -- Regra 5.
    constraint contagem_lista_token_unico unique (token),
    constraint contagem_lista_da_contagem unique (estabelecimento_id, contagem_id, id),
    -- enviada = o funcionário ainda não mandou; recebida e aceita têm a hora do envio
    check ((status = 'ENVIADA') = (recebida_em is null)),
    foreign key (estabelecimento_id, contagem_id) references contagem (estabelecimento_id, id),
    foreign key (estabelecimento_id, funcionario_id) references funcionario (estabelecimento_id, id)
);

create table contagem_lista_item (
    estabelecimento_id   uuid    not null,
    contagem_id          uuid    not null,
    lista_id             uuid    not null,
    item_id              uuid    not null,
    posicao              integer not null,
    quantidade_informada numeric check (quantidade_informada >= 0),
    primary key (estabelecimento_id, lista_id, item_id),
    -- cada item vai para uma lista só na mesma contagem: nunca duas quantidades para o mesmo item
    constraint item_em_uma_lista_so unique (estabelecimento_id, contagem_id, item_id),
    foreign key (estabelecimento_id, contagem_id, lista_id)
        references contagem_lista (estabelecimento_id, contagem_id, id),
    foreign key (estabelecimento_id, item_id) references item (estabelecimento_id, id)
);

-- Cotação: a rodada, a parte de cada fornecedor e o que ele respondeu.
create table cotacao (
    ordem              bigint      generated always as identity,
    id                 uuid        primary key,
    estabelecimento_id uuid        not null references estabelecimento (id),
    contagem_id        uuid        not null,
    data_abertura      timestamptz not null,
    prazo_limite       timestamptz not null,
    status             text        not null check (status in ('RASCUNHO', 'ENVIADA', 'PARCIAL', 'FECHADA')),
    constraint cotacao_do_restaurante unique (estabelecimento_id, id),
    check (prazo_limite > data_abertura),
    foreign key (estabelecimento_id, contagem_id) references contagem (estabelecimento_id, id)
);
-- Regra 4.
create unique index cotacao_uma_em_andamento on cotacao (estabelecimento_id) where status <> 'FECHADA';

create table cotacao_fornecedor (
    estabelecimento_id uuid        not null,
    cotacao_id         uuid        not null,
    fornecedor_id      uuid        not null,
    token              text,
    respondida_em      timestamptz,
    posicao            integer     not null,
    primary key (estabelecimento_id, cotacao_id, fornecedor_id),
    -- Regra 5. Nulo até o envio dos links.
    constraint cotacao_fornecedor_token_unico unique (token),
    foreign key (estabelecimento_id, cotacao_id) references cotacao (estabelecimento_id, id),
    foreign key (estabelecimento_id, fornecedor_id) references fornecedor (estabelecimento_id, id)
);

create table cotacao_item (
    estabelecimento_id    uuid    not null,
    cotacao_id            uuid    not null,
    fornecedor_id         uuid    not null,
    item_id               uuid    not null,
    posicao               integer not null,
    quantidade_solicitada numeric not null check (quantidade_solicitada > 0),
    situacao              text    not null check (situacao in ('COTADA', 'INDISPONIVEL', 'SEM_RESPOSTA')),
    preco_unitario        numeric check (preco_unitario > 0),
    observacao            text,
    primary key (estabelecimento_id, cotacao_id, fornecedor_id, item_id),
    -- só o item cotado tem preço
    check ((situacao = 'COTADA') = (preco_unitario is not null)),
    foreign key (estabelecimento_id, cotacao_id, fornecedor_id)
        references cotacao_fornecedor (estabelecimento_id, cotacao_id, fornecedor_id),
    foreign key (estabelecimento_id, item_id) references item (estabelecimento_id, id)
);

-- Trocas que o usuário fez no painel: o item vai para este fornecedor, por cima da sugestão.
create table cotacao_escolha_manual (
    estabelecimento_id uuid not null,
    cotacao_id         uuid not null,
    item_id            uuid not null,
    fornecedor_id      uuid not null,
    posicao            integer not null,
    primary key (estabelecimento_id, cotacao_id, item_id),
    -- só se escolhe quem recebeu o item na rodada
    foreign key (estabelecimento_id, cotacao_id, fornecedor_id, item_id)
        references cotacao_item (estabelecimento_id, cotacao_id, fornecedor_id, item_id)
);

-- Pedido: um por fornecedor, com o preço congelado no momento.
create table pedido (
    ordem              bigint generated always as identity,
    id                 uuid   primary key,
    estabelecimento_id uuid   not null references estabelecimento (id),
    cotacao_id         uuid   not null,
    fornecedor_id      uuid   not null,
    data               date   not null,
    status             text   not null check (status in ('RASCUNHO', 'ENVIADO', 'RECEBIDO')),
    constraint pedido_do_restaurante unique (estabelecimento_id, id),
    constraint um_pedido_por_fornecedor_na_cotacao unique (cotacao_id, fornecedor_id),
    foreign key (estabelecimento_id, cotacao_id) references cotacao (estabelecimento_id, id),
    foreign key (estabelecimento_id, fornecedor_id) references fornecedor (estabelecimento_id, id)
);

create table pedido_item (
    estabelecimento_id uuid    not null,
    pedido_id          uuid    not null,
    item_id            uuid    not null,
    posicao            integer not null,
    quantidade         numeric not null check (quantidade > 0),
    preco_unitario     numeric not null check (preco_unitario > 0),
    origem             text    not null check (origem in ('COTADO', 'ESTIMADO')),
    primary key (estabelecimento_id, pedido_id, item_id),
    foreign key (estabelecimento_id, pedido_id) references pedido (estabelecimento_id, id),
    foreign key (estabelecimento_id, item_id) references item (estabelecimento_id, id)
);

-- Preços praticados em compras de verdade: de onde sai o preço estimado de quem não respondeu.
create table historico_preco (
    ordem              bigint  generated always as identity primary key,
    estabelecimento_id uuid    not null,
    item_id            uuid    not null,
    fornecedor_id      uuid    not null,
    preco              numeric not null check (preco > 0),
    data               date    not null,
    foreign key (estabelecimento_id, item_id) references item (estabelecimento_id, id),
    foreign key (estabelecimento_id, fornecedor_id) references fornecedor (estabelecimento_id, id)
);
create index historico_preco_ultimo
    on historico_preco (estabelecimento_id, item_id, fornecedor_id, data desc, ordem desc);
