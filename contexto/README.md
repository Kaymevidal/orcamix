# Pasta de contexto — OrçaMix

Retrato do projeto em 2026-10-13 (fim do dia). Serve para retomar o trabalho em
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

**`mvnw clean verify` passa nos 4 módulos** (domain 184 testes, application 123,
persistence 143, web 50). O MVP está escrito; falta commitar, revisar e fazer o
deploy gratuito para o João.

## Primeira coisa a fazer na IDE nova

1. Abrir a **raiz** `OrçaMix` como projeto Maven (importar o `pom.xml` raiz, não um módulo).
2. Configurar o SDK do projeto para **JDK 21** (ver [03-ambiente.md](03-ambiente.md)).
3. Ativar **processamento de anotações / flag `-parameters`**: já vem do `pom.xml`,
   mas a IDE precisa importar o Maven para respeitar.
4. Rodar `mvnw clean verify` uma vez para confirmar que está tudo verde.
5. **Commitar** o que está no working tree (ver [02-falta.md](02-falta.md), item 1).
   Hoje nada do módulo web nem do pacote `semana` está commitado; o último commit é `dc251d4`.
