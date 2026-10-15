# O que falta (em ordem)

## 0. Já resolvido

Trilha de auditoria e redesenho commitados (`a52d9da`) e no GitHub privado
(`Kaymevidal/orcamix`). `Untitled.pdf` no `.gitignore`, e o limite de links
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
- Cookie de sessão `HttpOnly`/`Secure`/`SameSite` só sob HTTPS: conferido na
  stack do `deploy/` rodando no Docker local (cookie `Secure`, HSTS, HTTP → HTTPS);
  falta repetir no servidor de verdade.
- Aviso do Mockito (self-attach) nos testes web: inofensivo hoje; resolver
  adicionando o agente quando subir de JDK.

## 2. Deploy gratuito (MVP) — próximo marco do CLAUDE.md

Escolha: VM Always Free da Oracle Cloud (Ubuntu, de preferência Ampere A1), com
tudo em Docker. Pronto e testado no Docker local (`deploy/`):

- `Dockerfile` na raiz (jar comum, Java 21, usuário sem root) e
  `deploy/docker-compose.yml`: PostgreSQL 17, aplicação e Caddy (HTTPS automático
  pelo Let's Encrypt). Só as portas 80 e 443 ficam abertas;
- Flyway roda na subida (V1 e V2 aplicadas na primeira subida);
- `backup.sh` (pg_dump diário às 3h pelo cron, guarda 14 dias) e `atualizar.sh`
  (backup **antes** de pôr a versão nova no ar; se o backup falhar, não atualiza);
- `conta.sh criar|redefinir-senha` (senha pedida no terminal, nunca em argumento);
  o `ComandoDeAdministracao` não subia sem o servidor web e foi corrigido, com
  `ComandoDeAdministracaoTest`;
- `preparar-servidor.sh`: Docker, rclone, firewall da VM (80/443) e o cron do backup;
- healthcheck da aplicação, volta automática para a versão anterior no
  `atualizar.sh`, cópia do backup fora da VM e alerta (ver `.env.exemplo`).

Falta, e depende de conta/acesso do Kayo:

- criar a VM e abrir 80/443 na *Security List* da VCN;
- **passar a conta da Oracle para Pay As You Go** (cartão cadastrado, continua
  sem custo dentro do Always Free): conta só gratuita pode ter a VM recuperada
  pela Oracle quando fica ociosa por 7 dias (CPU, rede e memória baixas) — com o
  João usando uma vez por semana, é exatamente o caso. Pôr um alerta de orçamento
  de R$ 1 no console para saber se algo sair do gratuito;
- domínio: próprio (melhor para vender) ou `<ip-com-tracos>.sslip.io` no MVP;
- widget do Cloudflare Turnstile com esse domínio (site key e secret no `.env`);
- clonar o repositório na VM, `preparar-servidor.sh`, preencher `deploy/.env`,
  `docker compose up -d --build --wait`, `./conta.sh criar ...` para o João;
- backup fora da VM: bucket no Cloudflare R2 ou Backblaze B2 (fora da Oracle: se a
  conta for suspensa, o backup não vai junto), `rclone config` com remoto `crypt`
  e `ORCAMIX_BACKUP_REMOTO` no `.env`; check no healthchecks.io e
  `ORCAMIX_ALERTA_BACKUP`. Testar uma restauração uma vez;
- atualizar a seção "Estado atual" do `CLAUDE.md` quando o deploy fechar.

Ainda da revisão de engenharia (onda 2, não começada):

- vínculos fornecedor × item em lote (hoje é um por um na tela do fornecedor);
- o unique `(cotacao_id, fornecedor_id)` da V1 não começa por `estabelecimento_id`
  (baixo risco: o id da cotação já é único, mas destoa da regra das chaves compostas).

## 3. Depois do MVP (não começar antes de o João aprovar)

- **SaaS**: cadastro público com confirmação por e-mail, "esqueci minha senha",
  pagamento recorrente (e-mail via Resend/SMTP).
- **Preço** (decidido em 2026-10-15): plano único de R$ 149/mês; preço de
  fundador de R$ 99/mês, travado, para os 10 a 20 primeiros clientes; 30 dias
  grátis (duas rodadas de compra, no mínimo); anual com 2 meses grátis. Planos
  em níveis só quando houver recurso que os diferencie (várias unidades por
  conta, produto do fornecedor). O argumento: quem compra R$ 20 a 80 mil/mês
  em insumos e economiza 3% ganha R$ 600 a 2.400/mês.
- **Cobrança**: Mercado Pago (assinaturas), atrás de uma porta em
  `orcamix-application` — trocar de meio de pagamento não pode mexer no domínio.
- **Landing page e página de pagamento**: depois que o João aprovar, com prints
  e números da semana real dele (economia, depoimento). Marca no rodapé:
  KVM System.
- **Após a primeira venda de fora**: Oracle paga com redundância (PostgreSQL
  gerenciado ou segunda VM com réplica), conta opcional do fornecedor
  (dashboard, pedidos recebidos, despacho, produtos, perfil).
