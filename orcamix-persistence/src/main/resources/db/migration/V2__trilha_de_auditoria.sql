-- OrçaMix · V2 · trilha de auditoria
--
-- Quem fez o quê e quando, por restaurante. A trilha só cresce: o gatilho
-- barra UPDATE e DELETE, para que nem um erro de código nem um SQL escrito à
-- mão reescreva o que aconteceu.
--
-- O autor é o usuário logado, o funcionário que enviou a lista ou o fornecedor
-- que respondeu a cotação. Por isso autor_id não tem chave estrangeira: aponta
-- para tabelas diferentes conforme autor_tipo. O nome fica gravado junto, como
-- era no momento — renomear alguém depois não muda o passado.
--
-- Telefone e e-mail nunca entram no detalhe (LGPD): a aplicação grava só que
-- mudaram.

create table atividade (
    ordem              bigint      generated always as identity,
    id                 uuid        primary key,
    estabelecimento_id uuid        not null references estabelecimento (id),
    ocorrida_em        timestamptz not null,
    tipo               text        not null check (tipo ~ '^[A-Z][A-Z_]*$'),
    autor_tipo         text        not null check (autor_tipo in ('USUARIO', 'FUNCIONARIO', 'FORNECEDOR')),
    autor_id           uuid        not null,
    autor_nome         text        not null check (btrim(autor_nome) <> ''),
    detalhe            text        not null check (char_length(detalhe) <= 500)
);
create index atividade_mais_recente
    on atividade (estabelecimento_id, ocorrida_em desc, ordem desc);

create function impedir_alteracao_da_trilha() returns trigger
    language plpgsql as
$$
begin
    raise exception 'a trilha de auditoria só aceita inclusão (% recusado)', tg_op
        using errcode = 'restrict_violation';
end;
$$;

create trigger atividade_so_cresce
    before update or delete on atividade
    for each row execute function impedir_alteracao_da_trilha();
