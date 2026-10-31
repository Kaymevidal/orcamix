-- Licença vendida com implementação: quem autoriza é a KVM, não o provedor de
-- pagamento. A tabela da assinatura passa a guardar também a licença, para o
-- portão de acesso (AcessoDaConta) continuar sendo um só.

-- A checagem do plano nasceu sem nome na V4 (check em coluna). O Postgres a
-- chama de assinatura_plano_check, mas derrubar pelo nome fixo quebraria se o
-- nome fosse outro: aqui ela é descoberta antes de ser trocada.
do $$
declare
    nome text;
begin
    select con.conname into nome
      from pg_constraint con
      join pg_class cls on cls.oid = con.conrelid
     where cls.relname = 'assinatura'
       and con.contype = 'c'
       and pg_get_constraintdef(con.oid) like '%plano%';
    if nome is not null then
        execute format('alter table assinatura drop constraint %I', nome);
    end if;
end $$;

alter table assinatura
    add constraint assinatura_plano_check
        check (plano in ('MENSAL', 'ANUAL', 'LICENCA'));

-- Número do contrato assinado. Em licença, id_externo recebe o mesmo número.
alter table assinatura
    add column contrato text;

-- Valor pago uma vez pela implementação. Nulo em assinatura.
alter table assinatura
    add column valor_implementacao numeric(12, 2)
        check (valor_implementacao is null or valor_implementacao >= 0);

-- Quem, na KVM, conferiu o pagamento e liberou. Fica para a trilha.
alter table assinatura
    add column autorizada_por text;

-- Licença sem contrato não existe: o aceite dos termos vem dele.
alter table assinatura
    add constraint assinatura_licenca_tem_contrato
        check (plano <> 'LICENCA' or contrato is not null);
