-- Assinatura do cadastro público (Mercado Pago). Conta criada por comando de
-- administração (MVP do João) não tem linha aqui e continua liberada.

create table assinatura (
    estabelecimento_id uuid           not null primary key
        references estabelecimento (id),
    plano              text           not null
        check (plano in ('MENSAL', 'ANUAL')),
    status             text           not null
        check (status in ('PENDENTE', 'AUTORIZADA', 'PAUSADA', 'CANCELADA')),
    valor              numeric(12, 2) not null
        check (valor > 0),
    id_externo         text           not null unique,
    criado_em          timestamptz    not null,
    atualizado_em      timestamptz    not null
);

create index assinatura_por_status on assinatura (status);
