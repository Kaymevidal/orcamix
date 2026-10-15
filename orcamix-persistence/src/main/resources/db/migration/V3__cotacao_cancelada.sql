-- OrçaMix · V3 · cotação cancelada
--
-- O restaurante pode desistir de uma rodada sem gerar pedido (ninguém
-- respondeu, a contagem estava errada). Cancelada, ela deixa de contar como
-- "em andamento": a regra de uma cotação em andamento por restaurante passa a
-- ignorá-la, e a contagem pode ser cotada de novo.

alter table cotacao drop constraint cotacao_status_check;
alter table cotacao add constraint cotacao_status_check
    check (status in ('RASCUNHO', 'ENVIADA', 'PARCIAL', 'FECHADA', 'CANCELADA'));

drop index cotacao_uma_em_andamento;
create unique index cotacao_uma_em_andamento on cotacao (estabelecimento_id)
    where status not in ('FECHADA', 'CANCELADA');
