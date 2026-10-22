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

## 2. Deploy na AWS (MVP) — próximo marco do CLAUDE.md

Escolha: EC2 na AWS (Ubuntu 24.04, `t4g.small` ou `t3.small`, 2 GB), com tudo
em Docker. A conta da Oracle tinha problema; o `deploy/` já estava pronto e
testado no Docker local:

- `Dockerfile` na raiz (jar comum, Java 21, usuário sem root) e
  `deploy/docker-compose.yml`: PostgreSQL 17, aplicação e Caddy (HTTPS automático
  pelo Let's Encrypt). Só as portas 80 e 443 ficam abertas na app;
- Flyway roda na subida (V1 e V2 aplicadas na primeira subida);
- `backup.sh` (pg_dump diário às 3h pelo cron, guarda 14 dias) e `atualizar.sh`
  (backup **antes** de pôr a versão nova no ar; se o backup falhar, não atualiza);
- `conta.sh criar|redefinir-senha` (senha pedida no terminal, nunca em argumento);
  o `ComandoDeAdministracao` não subia sem o servidor web e foi corrigido, com
  `ComandoDeAdministracaoTest`;
- `preparar-servidor.sh`: Docker, rclone, firewall da VM (80/443) e o cron do backup;
- healthcheck da aplicação, volta automática para a versão anterior no
  `atualizar.sh`, cópia do backup fora da VM e alerta (ver `.env.exemplo`).

Infraestrutura AWS já criada (recriada em 2026-10-22; a instância e o key pair
antigos foram apagados):

| Recurso | Valor |
| --- | --- |
| Instance ID | `i-04869d3b4d6351d8e` |
| Elastic IP | `56.125.210.142` (`eipalloc-085308adfd3d7ec35`, associação `eipassoc-0f15ea65f36e6fbe3`) |
| Security Group | `sg-0d3a8a3d6d7b9dc3e` (`orcamix-sg`) |
| Disco | 20 GB gp3 |
| Key pair ativo | `orcamix-2` (o arquivo `.pem` fica com o Kayo, nunca no repositório) |

Organizations, Control Tower e IAM Identity Center não foram tocados.
Domínio sslip.io para o MVP: `56-125-210-142.sslip.io`. Conferir no Security Group
que o SSH (22) está restrito ao IP do Kayo e que 80/443 estão abertos.

Falta, e depende de conta/acesso do Kayo (os itens de conta, EC2, Elastic IP e
Security Group abaixo já estão feitos; segue valendo o restante):

- criar conta AWS no **plano Paid** (não Free): no Free a conta fecha sozinha
  em 6 meses ou quando o crédito acaba — com o João usando, isso derruba o
  site. Usar o crédito de até US$ 200 do Free Tier; pôr alerta de orçamento
  de US$ 1 no Billing;
- EC2 Ubuntu 24.04, `t4g.small` (ARM, mais barata) ou `t3.small` (x86),
  disco gp3 de 20–30 GB, **Elastic IP** (IP fixo quando a máquina reinicia);
- Security Group: SSH (22) só do seu IP; 80 e 443 abertos; região preferida
  `sa-east-1` (São Paulo) por latência e LGPD;
- domínio: próprio (melhor para vender) ou `<ip-com-tracos>.sslip.io` no MVP;
- widget do Cloudflare Turnstile com esse domínio (site key e secret no `.env`);
- clonar o repositório na VM, `preparar-servidor.sh`, preencher `deploy/.env`,
  `docker compose up -d --build --wait`, `./conta.sh criar ...` para o João;
- backup fora da VM: bucket no Cloudflare R2 ou Backblaze B2 (fora da AWS: se a
  conta for suspensa, o backup não vai junto), `rclone config` com remoto `crypt`
  e `ORCAMIX_BACKUP_REMOTO` no `.env`; check no healthchecks.io e
  `ORCAMIX_ALERTA_BACKUP`. Testar uma restauração uma vez;
- atualizar a seção "Estado atual" do `CLAUDE.md` quando o deploy fechar.

Ainda da revisão de engenharia (onda 2, não começada):

- vínculos fornecedor × item em lote (hoje é um por um na tela do fornecedor);
- o unique `(cotacao_id, fornecedor_id)` da V1 não começa por `estabelecimento_id`
  (baixo risco: o id da cotação já é único, mas destoa da regra das chaves compostas).

## 3. Landing, preço e Mercado Pago (feito em 2026-10-16)

- Landing em `/` (KVM System no rodapé), `/assinar` com cadastro + checkout,
  webhook `/webhooks/mercadopago`, migration `V4__assinatura.sql`.
- **Preço**: R$ 149/mês; anual = 10× o mensal (R$ 1.490/ano, 2 meses grátis),
  exibido também como R$ 124,17/mês (1.490 ÷ 12); 30 dias grátis. Sem preço fundador.
- Conta do `conta.sh` (João) não exige assinatura.
- Token: `ORCAMIX_MERCADOPAGO_ACCESS_TOKEN`. Sem token, checkout falso (dev).

## 4. Depois que o João aprovar

- Confirmação por e-mail e "esqueci minha senha" (Resend/SMTP).
- Prints/números reais do João na landing (substituir as molduras).
- Cortar acesso se a assinatura estiver cancelada (hoje só registra o status).
- **Após a primeira venda de fora**: AWS paga com redundância (RDS PostgreSQL
  ou segunda EC2 com réplica), conta opcional do fornecedor (dashboard,
  pedidos recebidos, despacho, produtos, perfil).
