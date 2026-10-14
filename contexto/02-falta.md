# O que falta (em ordem)

Já resolvido: tudo commitado, `Untitled.pdf` no `.gitignore`, e o limite de links
tem teste (`FiltroDeLimiteDeLinksTest`, sem servlet path, para não mascarar o bug).
Nota: `FiltroDeLoginTest` ainda chama `setServletPath` — o `LoginEHeadersWebTest`
cobre o caminho real, mas vale tirar essa chamada do unitário.

## 1. Revisão antes de o João usar

- Rever o `git diff` dos ajustes em application/persistence (pequenos, não
  descritos por item aqui).
- Conferir a lista "O que nunca fazer" do CLAUDE.md contra o web: nenhuma consulta
  sem `estabelecimento_id`; funcionário nunca vê a lista/contagem depois do envio;
  fornecedor nunca vê total, estoque ou preço alheio; nenhum stacktrace na tela.
- Captcha: definir `ORCAMIX_TURNSTILE_SITE_KEY` e `ORCAMIX_TURNSTILE_SECRET` em
  produção; `orcamix.captcha.modo=desligado` só em desenvolvimento/teste (a
  aplicação recusa subir com captcha ligado e sem chaves).
- Atrás de proxy/HTTPS da hospedagem: conferir `getRemoteAddr()` (os limites por IP
  usam ele; sem `server.forward-headers-strategy` correta, todos parecem um IP só).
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
