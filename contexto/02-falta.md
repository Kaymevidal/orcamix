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
| Estado | Running, região `sa-east-1` |
| Tipo / AMI | `t4g.small` (ARM), `ami-03ac7c74ff48df594` (Ubuntu 24.04 LTS arm64) |
| IP privado / DNS | `172.31.17.244` / `ec2-56-125-210-142.sa-east-1.compute.amazonaws.com` |
| Disco | 20 GiB gp3, 3000 IOPS (`vol-0c41bcf8fa5b36588`) |
| Key pairs | `orcamix-2` (ativo) e `kvm-prod`; o `orcamix` antigo foi apagado. O `.pem` fica com o Kayo, nunca no repositório |
| Plano da conta | Pago (inferido: sumiram o banner do plano gratuito, o contador de créditos e o botão "Upgrade plan") |
| Budgets | `Alerta-1 dólar` (US$ 1, mede uso bruto) e `Alerta-40-dolares` (US$ 40) |

Acesso: `ssh -i ~/.ssh/orcamix-2.pem ubuntu@56.125.210.142`.

Conta raiz, MFA, usuários IAM, chaves de acesso, Organizations, Control Tower e
IAM Identity Center não foram tocados.

**Pendências da AWS (antes de confiar nos alertas):**

Conferido no console em 2026-10-22:

1. **PENDENTE — e-mail `kayomeiravidal@gmail.com` não verificado** nos dois budgets
   (`kvmsystemm@gmail.com` já está verificado). Procurar o e-mail de verificação da
   AWS nessa caixa e clicar no link. Até lá só o `kvmsystemm` recebe alertas.
2. Resolvido: os dois budgets já excluem Crédito e reembolso (medem uso bruto);
   o aviso anterior de que o de US$ 40 ficaria mudo estava errado.
3. Resolvido: créditos de US$ 140 no total (3 lançamentos: US$ 100 em 16/10, mais
   US$ 20 em 18/10 e US$ 20 em 21/10, estes por criar o budget), todos expiram em
   16/10/2027. A "divergência" de US$ 120 contra US$ 140 era o saldo subindo.
4. A AWS não mostra rótulo de plano ("Paid"/"Free") em nenhuma tela; a conta paga
   continua sendo inferência pelos sinais indiretos. Não clicar em "Try out the new
   page" da página Account (cita Organizations).
5. Security Group `orcamix-sg`: 80 e 443 abertas ao mundo, 22 só para
   `189.99.167.216/32`. Se o IP residencial mudar, o SSH para de entrar: editar a
   regra 22 ("Meu IP").
6. Consumo já começou (US$ 0,13): o alerta de 85% do budget de US$ 1 deve disparar
   em poucos dias.

**Lacunas de publicação (2026-10-23):**

| # | Lacuna | Situação |
| --- | --- | --- |
| 1 | App rodando de verdade na nuvem (build Docker, HTTPS, Turnstile, cookie `Secure`, rollback do `atualizar.sh`) | **aberta**: falta `.env` completo e `docker compose up` no servidor |
| 2 | Restaurar um backup da R2 com `pg_restore` | **aberta**: testar depois que o app estiver no ar |
| 3 | Política de privacidade e termos | **feita**: `/privacidade`, `/termos`, aceite obrigatório no cadastro. **Texto escrito por mim, sem CNPJ/endereço da KVM System: revisar com advogado antes de abrir ao público** |
| 4 | Assinatura bloqueia o uso | **feita**: `AcessoDaConta`, `FiltroDeAssinatura`, `/conta-inativa` |
| 5 | Confirmação de e-mail e "esqueci minha senha" | **adiada de propósito**: só antes de abrir ao público, depois do João; exige conta Resend e domínio próprio |
| 6 | Alerta de queda | **feita no código**: `deploy/monitorar.sh`; falta criar o check no healthchecks.io e pôr `ORCAMIX_ALERTA_SITE` no `.env` |
| 7 | Deploy automático sem teste / CI | **parcial**: CI em `deploy/github-ci.yml.exemplo`, falta `gh auth refresh -s workflow` |

**Estado do deploy na EC2 (2026-10-22):**

- Feito no servidor (2026-10-22): `preparar-servidor.sh` completo (Docker 2.40 compose,
  rclone, swap de 2 GB, cron do backup às 3h); chave de deploy somente leitura
  cadastrada no GitHub; `~/orcamix` é um clone do GitHub; `deploy/.env` criado com
  senha do banco gerada; rclone com remoto `r2` e `r2-cripto` testado (o nome do
  arquivo aparece embaralhado no bucket). A senha e o salt do crypt foram mostrados
  uma vez no terminal: guardar no gerenciador de senhas.
- **Falta no `.env` do servidor**: `ORCAMIX_TURNSTILE_SECRET` e
  `ORCAMIX_MERCADOPAGO_ACCESS_TOKEN` (hoje `PREENCHER`) e, opcional,
  `ORCAMIX_ALERTA_BACKUP`. Depois: `docker compose up -d --build --wait`,
  `./conta.sh criar ...` e `./ativar-deploy-automatico.sh`.
- A regra 22 do `orcamix-sg` foi trocada para o IP `45.65.204.216/32`; com IP
  residencial dinâmico, repetir quando o SSH der timeout.
- **Deploy automático pelo GitHub** (commitado, ainda não ligado): o servidor puxa o
  `main` de 2 em 2 minutos (`deploy/deploy-automatico.sh`, cron instalado por
  `deploy/ativar-deploy-automatico.sh`) e roda o `atualizar.sh` (backup, build,
  volta a versão anterior se a nova não ficar saudável). É pull, e não
  GitHub Actions por SSH, porque a porta 22 só aceita o IP do Kayo. Para ligar:
  1. no servidor: `ssh-keygen -t ed25519 -N '' -f ~/.ssh/orcamix-github`;
  2. GitHub > repositório > Settings > Deploy keys: colar a `.pub`, **sem** escrita;
  3. `git clone git@github.com:Kaymevidal/orcamix.git`, depois preencher o `.env`
     e `deploy/ativar-deploy-automatico.sh`.
  Todo push no `main` vai ao ar sem passar por teste: o `mvnw clean verify` local
  continua obrigatório antes de commitar.
- **CI no GitHub** (roda o `verify` a cada push): o arquivo está em
  `deploy/github-ci.yml.exemplo`. O push foi recusado porque o token do `gh` não tem
  o escopo `workflow`. Rodar `gh auth refresh -s workflow` (abre o navegador) e mover
  o arquivo para `.github/workflows/ci.yml`.
- Ver o app local: `DesenvolvimentoLocal` (ver `03-ambiente.md`). A porta 8080 estava
  ocupada por outro processo do OrçaFood (PID 9400, da outra IDE); o meu rodou na 8081
  com `--server.port=8081`.
- Não existe `package.json` no OrçaFood: a landing é uma página Thymeleaf do próprio
  `orcamix-web` (`/`), então não há `npm` a rodar nela.

Cloudflare, pronto em 2026-10-22:

- Widget Turnstile `orcamix` (Managed), hostname `56-125-210-142.sslip.io`.
  Site Key (pública): `0x4AAAAAAAFg8is13WcxWI8iy`. A Secret Key está com o Kayo.
  Ao trocar para domínio próprio, **adicionar** o hostname novo no widget.
- Bucket R2 `orcamix-backups` (Standard, acesso público desabilitado) e token
  `orcamix-backups-rw` (Object Read & Write só nesse bucket, sem expiração). Account
  ID `03ad4d13d31e9a5e55ff76483da4cd25`; endpoint
  `https://03ad4d13d31e9a5e55ff76483da4cd25.r2.cloudflarestorage.com`. Access Key e
  Secret ficam só com o Kayo e no `rclone.conf` do servidor, nunca no repositório.
- O backup do projeto usa **rclone com crypt**, não restic: no `.env`,
  `ORCAMIX_BACKUP_REMOTO=r2-cripto:orcamix`. Remoto `r2` (S3/Cloudflare, bucket
  `orcamix-backups`) e `r2-cripto` (crypt por cima). A senha do crypt vai para o
  gerenciador de senhas; sem ela o backup não abre.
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
