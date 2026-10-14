# O que falta (em ordem)

## 0. Commitar a trilha de auditoria e o redesenho

Build verde (`mvnw clean verify`) e revisão de segurança feitas em 2026-10-14;
falta só o commit. Antes de produção: a V2 cria a tabela `atividade` — snapshot
do banco antes, como toda migration.

Já resolvido: tudo commitado, `Untitled.pdf` no `.gitignore`, e o limite de links
tem teste (`FiltroDeLimiteDeLinksTest`, sem servlet path, para não mascarar o bug).
Nota: `FiltroDeLoginTest` ainda chama `setServletPath` — o `LoginEHeadersWebTest`
cobre o caminho real, mas vale tirar essa chamada do unitário.

## 1. Revisão antes de o João usar

Revisão do web contra "O que nunca fazer" (feita em 2026-10-14):

- OK: o web não tem SQL nem recebe `estabelecimento_id` do pedido (vem da sessão ou
  do token); nenhum `th:utext`; nenhum log de token ou senha; páginas de link sem
  estoque, consumo, total ou preço alheio; erro sempre com código, sem stacktrace;
  sem login para funcionário/fornecedor.
- Não revisado: o `git diff` dos ajustes em application/persistence (pequenos).

Pendências que dependem da hospedagem real:

- Captcha: definir `ORCAMIX_TURNSTILE_SITE_KEY` e `ORCAMIX_TURNSTILE_SECRET` em
  produção; `orcamix.captcha.modo=desligado` só em desenvolvimento/teste (a
  aplicação recusa subir com captcha ligado e sem chaves).
- **Proxy**: usar `ORCAMIX_FORWARD_HEADERS=native`, não `framework`. Só o Tomcat troca
  `getRemoteAddr()` pelo IP do cliente; com `framework` todos os usuários dividem
  o limite do IP do proxy (30 logins/15 min e 120 links/min para o restaurante
  inteiro). O comentário do `application.properties` estava errado e foi corrigido.
  Conferir também que o proxy da hospedagem está em faixa privada (o Tomcat só
  confia nas internas por padrão).
- Cookie de sessão `HttpOnly`/`Secure`/`SameSite` só sob HTTPS — validar na
  hospedagem real (nos testes `secure=false`).
- Aviso do Mockito (self-attach) nos testes web: inofensivo hoje; resolver
  adicionando o agente quando subir de JDK.

## 2. Deploy gratuito (MVP) — próximo marco do CLAUDE.md

- escolher hospedagem e PostgreSQL gerenciado em plano gratuito, sem recurso que
  prenda ao provedor (jar comum, PostgreSQL padrão, tudo por variável de ambiente);
- migrations Flyway rodando na subida;
- backup automático diário e **snapshot antes de toda migration em produção**;
- HTTPS obrigatório; variáveis: banco, `orcamix.url-publica`, captcha;
- criar a conta do João pelo `ComandoDeAdministracao`;
- atualizar a seção "Estado atual" do `CLAUDE.md` quando o deploy fechar.

## 3. Depois do MVP (não começar antes de o João aprovar)

- **SaaS**: cadastro público com confirmação por e-mail, "esqueci minha senha",
  pagamento recorrente (e-mail via Resend/SMTP).
- **Após a primeira venda de fora**: AWS (SES), conta opcional do fornecedor
  (dashboard, pedidos recebidos, despacho, produtos, perfil).
