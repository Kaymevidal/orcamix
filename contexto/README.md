# Pasta de contexto — OrçaMix

Retrato do projeto em 2026-10-14. Serve para retomar o trabalho em
outra IDE, ou com outra pessoa/ferramenta, sem reler nenhuma conversa.

| Arquivo | Conteúdo |
| --- | --- |
| [01-feito.md](01-feito.md) | tudo o que já está pronto, por módulo |
| [02-falta.md](02-falta.md) | o que falta, em ordem |
| [03-ambiente.md](03-ambiente.md) | como abrir, rodar e testar em qualquer IDE; armadilhas já encontradas |

A fonte de verdade das regras continua sendo o `CLAUDE.md` na raiz. Leia-o antes
de escrever código. Estes arquivos descrevem *estado*, não regra: se divergirem,
vale o `CLAUDE.md`.

## Em uma frase

**`mvnw clean verify` passa nos 4 módulos** (domain 253 testes, application 180,
persistence 212, web 177; verificado em 2026-10-22, commit `f19e603`). O MVP está
escrito e commitado, com a revisão de segurança do web feita. A EC2 na AWS já existe
(ver [02-falta.md](02-falta.md)); falta pôr o app no ar nela.

Atenção: há uma pasta `OrçaMix/` dentro da raiz que é uma cópia inteira do projeto
(com `.git` próprio). Não está no git; confira e apague se for lixo.
Para ver rodando: `DesenvolvimentoLocal` (ver [03-ambiente.md](03-ambiente.md)),
login `dev@orcamix.local` / `senha-de-dev-123`.

## Primeira coisa a fazer na IDE nova

1. Abrir a **raiz** `OrçaMix` como projeto Maven (importar o `pom.xml` raiz, não um módulo).
2. Configurar o SDK do projeto para **JDK 21** (ver [03-ambiente.md](03-ambiente.md)).
3. Ativar **processamento de anotações / flag `-parameters`**: já vem do `pom.xml`,
   mas a IDE precisa importar o Maven para respeitar.
4. Rodar `mvnw clean verify` uma vez para confirmar que está tudo verde.
5. Seguir [02-falta.md](02-falta.md): revisão, depois deploy gratuito. Tudo está commitado.
