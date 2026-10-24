-- OrçaFood · V5 · aceite dos termos de uso e da política de privacidade
-- Guarda quando e qual versão do texto o restaurante aceitou no cadastro público.
-- Nulas nas assinaturas anteriores a esta migration; as duas colunas andam juntas.

alter table assinatura
    add column termos_aceitos_em timestamptz,
    add column versao_dos_termos text,
    add constraint assinatura_aceite_completo
        check ((termos_aceitos_em is null) = (versao_dos_termos is null));
