# OrçaFood

SaaS de compras e cotação que conecta restaurante e fornecedor.

O restaurante conta o estoque, o sistema calcula o que precisa ser comprado, dispara
uma rodada de cotação para os fornecedores e monta o pedido para quem ofereceu o
melhor preço. Funcionários e fornecedores participam por link enviado no WhatsApp,
sem cadastro e sem login.

> **Sobre o nome:** o produto se chama **OrçaFood**. Os identificadores técnicos
> (pacote Java `br.com.kvmsystem.orcamix`, módulos Maven, variáveis `ORCAMIX_*`,
> nome do banco e dos containers) continuam como `orcamix`, nome anterior do projeto.
> A troca foi feita só na camada que o usuário lê, de propósito: renomear os
> identificadores quebraria o banco e as migrations já aplicadas em servidor, sem
> nenhum ganho para quem usa.

## O problema

Restaurante de pequeno e médio porte compra insumo toda semana de vários fornecedores.
Na prática isso é feito no caderno e no WhatsApp: alguém conta o estoque, manda mensagem
para cinco fornecedores, recebe cinco listas de preço em formatos diferentes e compara de
cabeça. O resultado é compra a mais do que precisa, compra do fornecedor mais caro por
distração, e nenhum histórico para saber se o preço subiu.

O OrçaFood transforma esse ciclo em um fluxo fechado, mantendo o WhatsApp como canal —
porque é onde o fornecedor já está — e tirando dele a parte que o WhatsApp faz mal:
cálculo, comparação e histórico.

## Fluxo da semana

1. **Contagem** — o responsável divide os itens em listas por funcionário. Cada um recebe
   um link e vê só a lista dele.
2. **Revisão** — o responsável aceita ou devolve cada lista. Quantidade de funcionário só
   entra na contagem depois do aceite.
3. **Necessidade** — o sistema calcula quanto comprar de cada item, arredondando para a
   embalagem mínima do fornecedor.
4. **Cotação** — uma rodada é aberta e cada fornecedor recebe um link único, com prazo.
   Ele responde preço e disponibilidade na própria página.
5. **Comparação** — painel com preço unitário e total por fornecedor, quanto cada um está
   acima do melhor preço, e o custo de cada troca manual.
6. **Pedido** — o pedido de cada fornecedor sai por mensagem pré-preenchida no WhatsApp.

## Funcionalidades

- Cadastro de itens, fornecedores e funcionários, com importação de planilha `.xlsx`/`.csv`
- Contagem de estoque direta ou dividida em listas por funcionário, com revisão e recontagem
- Cálculo de necessidade de compra com arredondamento por embalagem
- Rodada de cotação com link público por fornecedor, prazo e prorrogação
- Lançamento manual de preços para fornecedor que respondeu fora do sistema
- Painel de comparação com totais, diferença para o melhor preço e sobrescrita manual
- Geração de pedido e mensagem de WhatsApp por fornecedor
- Multi-estabelecimento com isolamento garantido no código e no banco
- Trilha de auditoria imutável (quem fez o quê e quando), com tela e exportação CSV
- Indicadores da semana em reais: valor do estoque, economia sobre a compra anterior, total da última compra
- Contas de restaurante com login por e-mail e senha, captcha e limite de tentativas
- Assinatura via Mercado Pago, com controle de acesso por situação do pagamento
- Tema claro e escuro, layout responsivo, acessibilidade revisada (WCAG 2.1 AA)

## Arquitetura

Maven multi-módulo, com a dependência sempre apontando para dentro:

```
orcamix-parent
├── orcamix-domain       entidades e regras de negócio. Java puro, zero framework
├── orcamix-application  casos de uso e portas (interfaces). Depende só de domain
├── orcamix-persistence  PostgreSQL + Flyway, SQL explícito. Implementa as portas
└── orcamix-web          Spring Boot: telas, páginas por link, login. Monta tudo
```

A regra não é convenção documentada, é verificada no build: o `maven-enforcer-plugin`
em `orcamix-domain/pom.xml` proíbe **qualquer** dependência de compilação, runtime ou
provided no módulo de domínio — só dependências de teste passam. O `orcamix-application`
tem a regra equivalente, limitando-o a `orcamix-domain`. Se alguém anotar uma entidade de
domínio com `@Entity`, o build quebra.

Isso é o que permitiu trocar a interface desktop original pela web sem reescrever nenhuma
regra de negócio.

Detalhes de decisão de arquitetura, convenções de código e o modelo de segurança dos links
públicos estão em [docs/ARQUITETURA.md](docs/ARQUITETURA.md).

## Stack

| Peça | Escolha |
| --- | --- |
| Linguagem | Java 21 |
| Container | Spring Boot 4.1.1 |
| Banco | PostgreSQL 17 |
| Acesso ao banco | Spring JDBC (`JdbcClient`) com SQL escrito à mão — sem JPA/Hibernate |
| Migrations | Flyway, desde a V1 |
| Interface | Thymeleaf + htmx, CSS próprio |
| Segurança | Spring Security, Cloudflare Turnstile (captcha) |
| Planilhas | fastexcel |
| Pagamento | Mercado Pago (assinaturas), atrás de uma porta em `orcamix-application` |
| Testes | JUnit 5 + AssertJ + PostgreSQL embutido |
| Build | Maven (wrapper incluído) |
| Deploy | Docker Compose + Caddy (HTTPS automático) |

## Pré-requisitos

- **JDK 21** com `JAVA_HOME` apontando para ele

Só isso. Maven não precisa estar instalado (o wrapper `mvnw` cuida disso) e PostgreSQL
não precisa estar instalado: tanto os testes quanto o modo de desenvolvimento sobem um
PostgreSQL embutido, distribuído como dependência Maven.

## Instalação e execução

```bash
git clone https://github.com/Kaymevidal/orcamix.git
cd orcamix
./mvnw clean verify          # build completo com todos os testes
```

Para rodar a aplicação localmente, execute o `main` da classe
`orcamix-web/src/test/java/br/com/kvmsystem/orcamix/web/DesenvolvimentoLocal.java`.
Ela sobe um PostgreSQL embutido, aplica as migrations, desliga o captcha, libera o cookie
sem HTTPS e cria uma conta de desenvolvimento. A aplicação fica em
<http://localhost:8080> e as credenciais de desenvolvimento estão declaradas na própria
classe.

Os dados ficam em `.dev-data/`, fora do git. Apague a pasta para recomeçar do zero.

Passo a passo por IDE, comandos alternativos e armadilhas já mapeadas estão em
[docs/DESENVOLVIMENTO.md](docs/DESENVOLVIMENTO.md).

## Estrutura do projeto

```
orcamix/
├── orcamix-domain/          regras de negócio em Java puro
│   └── src/main/java/.../domain/
│       ├── contagem/        contagem de estoque e listas por funcionário
│       ├── cotacao/         rodada de cotação, respostas e prazos
│       ├── necessidade/     cálculo de quanto comprar
│       ├── comparacao/      escolha de fornecedor e totais
│       ├── pedido/          pedido fechado
│       ├── auditoria/       trilha de atividades
│       └── indicadores/     números da semana
├── orcamix-application/     casos de uso e portas
│   └── src/main/java/.../application/
│       ├── port/            interfaces de repositório e serviços externos
│       ├── erro/            catálogo de erros com código
│       └── ...              um pacote por área de uso
├── orcamix-persistence/     repositórios JDBC e migrations Flyway
│   └── src/main/resources/db/migration/   V1 a V5
├── orcamix-web/             controllers, templates Thymeleaf, estáticos
├── deploy/                  Docker Compose, Caddy, backup, atualização, monitoramento
└── docs/                    arquitetura e guia de desenvolvimento
```

## Testes

58 classes de teste e 418 métodos anotados, concentrados onde um erro custa dinheiro ao
cliente: o cálculo de quanto comprar e a escolha de quem comprar.

```bash
./mvnw clean verify                          # tudo
./mvnw -pl orcamix-domain test               # só as regras de negócio
./mvnw -pl orcamix-persistence -am verify    # persistência sobre PostgreSQL de verdade
```

Como é testado:

- **Regras de negócio** — testes parametrizados com tabela de casos, cobrindo as bordas
  (estoque maior que o consumo, item sem contagem na rodada, arredondamento de embalagem,
  empate entre fornecedores). Teste que só confirma o caminho feliz não é aceito.
- **Casos de uso** — rodam contra um `BancoEmMemoria` que guarda cópias das entidades, de
  modo que esquecer um `save()` faz o teste falhar. `FluxoDaSemanaTest` percorre a semana
  inteira de ponta a ponta.
- **Persistência** — contra PostgreSQL real, não H2. O próprio teste sobe o banco embutido.
  Os casos de uso de `orcamix-application` rodam **de novo** nesse banco, então um teste
  novo de caso de uso já vale para os dois.
- **Banco** — `EsquemaDoBancoTest` verifica o que o banco recusa sozinho (gatilhos que
  barram `DELETE`, chaves compostas por estabelecimento, unicidade de token).
  `ConcorrenciaTest` cobre envios simultâneos.

## Deploy

A pasta `deploy/` traz a infraestrutura como código: Docker Compose com PostgreSQL,
aplicação e Caddy com HTTPS automático; `atualizar.sh` faz backup antes de atualizar e
reverte sozinho se a versão nova não ficar saudável; `backup.sh` roda diariamente com
cópia criptografada fora do servidor; `monitorar.sh` avisa quando o site cai.

As migrations são aplicadas na subida da aplicação.

## Estado atual

MVP completo e em validação com um restaurante piloto. Os quatro módulos estão escritos
e testados, o deploy está automatizado e a landing com cadastro e cobrança está publicada.

Próximos passos, nesta ordem:

1. Operação real de uma semana completa com o restaurante piloto
2. Confirmação de e-mail e recuperação de senha por e-mail
3. Área do fornecedor (dashboard, pedidos recebidos, despacho), mantendo a cotação por
   link sem login

## Licença

Ainda não definida. Até que uma licença seja adicionada, o código é de todos os direitos
reservados — está público para avaliação técnica, não para reuso.

---

Desenvolvido por [Kayo Vidal](https://github.com/Kaymevidal).
