# O que falta (em ordem)

## 0. Falha conhecida: limite de requisições por link sem teste

`FiltroDeLimiteDeLinks` (429 depois de `requisicoesDeLinkPorMinuto`, padrão 120 por
IP) **não tem nenhum teste** — confirmado por busca em `orcamix-web/src/test`.
Ele tinha o mesmo bug do `FiltroDeLogin` (`getServletPath()` vazio, filtro nunca
rodava); foi corrigido, mas sem teste nada impede de voltar. O limite de login
só foi descoberto porque tinha teste.

Fazer: teste que dispara `requisicoesDeLinkPorMinuto + 1` GETs em `/l/{token}`
(propriedade `orcamix.limites.requisicoes-de-link-por-minuto` baixa no teste) e
espera 429 com `Retry-After: 60`, e que a 1ª ainda responde normalmente.
Também vale um teste unitário do filtro com `MockHttpServletRequest` sem servlet path.

## 1. Commitar o que está pronto (build já verde)

Nada do web está no git. Sugestão de commits, nesta ordem, com `mvnw clean verify`
verde antes de cada um (regra do CLAUDE.md):

1. `application/semana` + ajustes em cadastro/portas/painel + implementações JDBC
   e dublês de teste correspondentes.
2. `pom.xml` (módulo web + `-parameters`).
3. `orcamix-web/`.

Não commitar `Untitled.pdf` (arquitetura desktop abandonada, fora do git por
decisão do CLAUDE.md): adicionar ao `.gitignore`.

## 2. Revisão antes de o João usar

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

## 3. Deploy gratuito (MVP) — próximo marco do CLAUDE.md

- escolher hospedagem e PostgreSQL gerenciado em plano gratuito, sem recurso que
  prenda ao provedor (jar comum, PostgreSQL padrão, tudo por variável de ambiente);
- migrations Flyway rodando na subida;
- backup automático diário e **snapshot antes de toda migration em produção**;
- HTTPS obrigatório; variáveis: banco, `orcamix.url-publica`, captcha;
- criar a conta do João pelo `ComandoDeAdministracao`;
- atualizar a seção "Estado atual" do `CLAUDE.md` quando o deploy fechar.

## 4. Depois do MVP (não começar antes de o João aprovar)

- **SaaS**: cadastro público com confirmação por e-mail, "esqueci minha senha",
  pagamento recorrente (e-mail via Resend/SMTP).
- **Após a primeira venda de fora**: AWS (SES), conta opcional do fornecedor
  (dashboard, pedidos recebidos, despacho, produtos, perfil).
