# CLAUDE.md

Instruções de projeto. Leia antes de escrever qualquer código.

## O que é

**OrçaFood**: SaaS de compras e cotação que conecta restaurante e fornecedor.
Sistema web, na nuvem. O restaurante usa pelo navegador, no PC ou no
celular, com e-mail e senha. Funcionário e fornecedor entram por um link
enviado no WhatsApp, sem cadastro e sem login.

Fluxo da semana: contagem de estoque dividida em listas por funcionário → o
responsável revisa e aceita → cálculo da necessidade → rodada de cotação
agrupada por fornecedor → link único por fornecedor → o fornecedor responde
na página → comparação de preços com totais → pedido enviado pelo WhatsApp.

O produto cresce em três etapas, e cada uma só começa quando a anterior se
provar:

**1. MVP (agora):** o fluxo acima, só para o João, que é o tester. Mensagens
pelo WhatsApp (`wa.me`). A conta do João é criada por nós. Já existem landing
pública, cadastro com Mercado Pago — confirmação por
e-mail e "esqueci minha senha" ainda não.

**2. SaaS (depois que o João aprovar):** confirmação por e-mail, "esqueci minha
senha" por e-mail (Resend/SMTP) e o que a semana real do João pedir — até a
primeira venda.

**3. Depois da primeira venda de fora:** infraestrutura paga na AWS, com
redundância, e o produto também para o fornecedor, que passa a ser cliente
pagante: dashboard, pedidos recebidos, despacho ("a caminho", avisando o
restaurante), os produtos que ele vende e perfil com foto e nome. A conta do
fornecedor é opcional: a cotação pelo link continua sem login.

Não é um projeto de uma entrega só. Vai ser vendido para outros
estabelecimentos. As decisões de estrutura aqui existem por causa disso.

O documento de arquitetura original (`Untitled.pdf`, fora do git) descreve a
versão desktop, que foi abandonada. Onde ele divergir deste arquivo, vale este
arquivo.

## Regra número um

`orcamix-domain` não importa Spring. Não importa JPA. Não importa nada de web.
Java puro, e só.

Isso não é estilo. É o que permite trocar a interface, o banco ou o framework
sem reescrever a regra de negócio — e foi o que permitiu trocar o desktop pela
web sem jogar fora nenhuma regra. Toda vez que anotar uma entidade de domínio
para o banco (ou para qualquer framework) parecer uma economia de vinte
minutos, é esse o momento em que o produto deixa de ser portável.

O domínio e o banco ficam em módulos diferentes: o SQL e o mapeamento entre
linha e entidade de domínio moram em `orcamix-persistence`, e o domínio nem
sabe que existe tabela. Sempre.

## Estrutura

Maven multi-módulo. Grupo: `br.com.kvmsystem.orcamix`.

**Nome.** O produto se chama **OrçaFood** (antes OrçaMix). O nome novo vale para tudo
que o usuário lê: landing, telas, mensagens, cobrança, documentação. Os
identificadores técnicos seguem `orcamix` (pacote, módulos, variáveis `ORCAMIX_*`,
banco, containers, chave `orcamix-tema` do navegador) para não quebrar o servidor
nem o banco já migrados. Os comentários das migrations do Flyway também ficam como
estão: mudar o arquivo muda o checksum e o Flyway recusa subir.

```
orcamix-parent
├── orcamix-domain       entidades e regras. Java puro, zero dependência de framework
├── orcamix-application  casos de uso e portas (interfaces). Depende só de domain
├── orcamix-persistence  PostgreSQL + Flyway, SQL explícito (Spring JDBC). Implementa as portas de repositório
└── orcamix-web          Spring Boot web: telas do restaurante, páginas por link, login. Monta tudo
```

Direção da dependência: sempre para dentro. Os adaptadores dependem de
`application`, que depende de `domain`. `domain` não depende de ninguém. O
enforcer do Maven barra dependência de framework em `domain` e `application`.

Antes de criar uma classe nova, diga em qual módulo ela vai e por quê. Se a
resposta não for óbvia, provavelmente ela está no lugar errado.

## Stack

| Peça | Escolha |
| --- | --- |
| Java | 21 LTS |
| Container | Spring Boot 4.1.x, web (a linha 3.5 já saiu do suporte) |
| Banco | PostgreSQL 17: no Docker da VM enquanto for gratuito; gerenciado quando passar a pagar |
| Acesso ao banco | Spring JDBC (`JdbcClient`) com SQL escrito à mão — sem JPA/Hibernate |
| Migrations | Flyway, desde a V1 |
| Testes | JUnit 5 + AssertJ |
| Build | Maven (wrapper) |
| UI | a decidir no início do `orcamix-web` |
| Hospedagem | AWS: EC2 no MVP e no SaaS (crédito Free Tier no começo); paga, com redundância, depois da primeira venda |
| E-mail | a partir do SaaS: Resend (grátis) por SMTP — trocar de serviço é só configuração |
| Pagamento | a partir do SaaS: Mercado Pago (assinaturas), atrás de uma porta em `orcamix-application`. Preço em `contexto/02-falta.md` |

A AWS é a hospedagem atual (a conta da Oracle tinha problema). Nada que
prenda a um provedor: PostgreSQL padrão, aplicação empacotada como um jar
comum no Docker, envio de e-mail por SMTP e backup fora da AWS. Se a conta
sumir ou for preciso mudar, subir em outro lugar tem que ser troca de
configuração, não reescrita.

## Convenções

**Idioma.** O domínio fala português, porque é a linguagem do negócio:
`Item`, `Fornecedor`, `Cotacao`, `calcularNecessidade()`. Sem acento em
identificador. Infraestrutura fala inglês: `ItemRepository`,
`TransactionRunner`, `findByAtivoTrue`.

**Dinheiro é sempre `BigDecimal`.** Nunca `double`, nunca `float`. Ponto
flutuante gera centavos fantasma que o cliente enxerga antes de você. No banco,
`numeric` — nunca `real` ou `double precision`.

**Unidade é enum**, nunca texto livre: `KG`, `UN`, `CX`, `L`, `MACO`. Se um item
entra como "kg" e outro como "Kg", a comparação de preço por unidade quebra em
silêncio.

**`Item`, `Fornecedor` e `Funcionario` nunca são apagados**, só marcados
`ativo = false`. Apagar quebra a referência do histórico, das contagens e dos
pedidos antigos.

**Erro nunca vira stacktrace na tela.** Mensagem em português, o que fazer e
um código curto — o catálogo é `orcamix-application/.../erro/Erro`. Os erros
`LNK` aparecem para quem entra por link e falam com o funcionário ou o
fornecedor, não com o restaurante. O suporte é remoto e depende disso.

## As duas regras que não podem errar

Vivem em `orcamix-domain`. São as partes do projeto onde cobertura de teste não
é negociável, porque se errarem o cliente compra errado.

**Quanto comprar:**

```
quantidadeAComprar = max(0, consumoSemanal - estoqueContado)
```

arredondado para cima até o múltiplo da `embalagemMinima` do fornecedor.

Bordas que precisam de teste:
- estoque maior que o consumo devolve zero, nunca negativo
- item sem contagem na rodada **não entra na cotação**, e a tela avisa quantos
  ficaram de fora. Comprar o consumo inteiro de um item não contado é pior que
  não comprar
- pedir 2,3 caixas não existe: sempre sobe para a embalagem

**De quem comprar:**

Entre os fornecedores que responderam e marcaram o item como disponível, vence
o menor preço unitário. Em empate, vence quem já ganhou mais itens na mesma
rodada — isso reduz o número de pedidos separados.

Três coisas que o algoritmo não decide sozinho:
- **pedido mínimo**: se espalhar um item para cada um de oito fornecedores,
  nenhum entrega. Mostrar o total por fornecedor e deixar o usuário consolidar
- **fornecedor que não respondeu**: usar o último preço praticado, exibido
  como estimado e nunca como cotado. Sem isso o painel trava na segunda de manhã
- **o usuário sobrescreve qualquer escolha com um clique.** Prazo de entrega,
  qualidade e relacionamento não estão na tabela de preço

O painel sempre mostra o preço por unidade **e** o total: o total da compra,
o total da resposta de cada fornecedor, quanto cada um está acima do melhor
preço, o pedido que vai para cada um e quanto cada troca do usuário custa a
mais ou a menos. Quando o menor preço por unidade não é o menor total da linha
(embalagem maior obriga a levar mais), o painel avisa a economia de trocar —
o sistema não troca sozinho, porque a unidade a mais pode servir na semana
seguinte.

## Contas e login do restaurante

Desde o MVP:

- login por **e-mail e senha**. Senha guardada só como hash forte (bcrypt ou
  argon2), nunca em texto; mínimo de 8 caracteres
- **captcha** e **limite de tentativas** (por IP e por e-mail) no login
- mensagem de erro que não revela quem tem conta: "e-mail ou senha incorretos"
- sessão em cookie `HttpOnly`, `Secure` e `SameSite`, só por HTTPS
- cada conta é um estabelecimento. Ela começa com um usuário, mas o banco já
  nasce com vários usuários por estabelecimento, para "convidar sócio ou
  gerente" entrar depois sem mudar a estrutura
- **funcionário e fornecedor nunca têm login**

No MVP, a conta do João é criada por nós, por um comando de administração.
Senha esquecida, nós redefinimos.

No SaaS entram:

- **cadastro público do restaurante**: nome do estabelecimento, e-mail e
  senha, com captcha e limite de tentativas
- e-mail confirmado antes de usar
- "esqueci minha senha" com link por e-mail, de uso único e validade curta, e
  a resposta neutra "se o e-mail estiver cadastrado, enviamos o link"

## Contagem por funcionário

- O responsável escolhe os itens de cada funcionário. **Cada item vai para
  uma lista só** na mesma contagem: nunca duas quantidades para o mesmo item
- O funcionário recebe o link pelo WhatsApp e vê só os itens da lista dele, na
  ordem do estoque (por local, depois por nome)
- **O link vale para um envio só.** Enviou, o link fecha: a página só agradece,
  não mostra mais os itens nem o que ele digitou. Os números ficam só na conta
  do restaurante
- Quantidade de funcionário **só entra na contagem quando o responsável
  aceita**. Se ele pedir recontagem, a lista volta vazia com um **link novo**, e
  o antigo deixa de valer
- Não fecha a contagem com lista esperando revisão — seria jogar fora uma
  contagem feita. Lista que o funcionário nunca enviou não impede: os itens
  dela ficam sem contagem e fora da cotação

## Links públicos

Funcionário e fornecedor entram por link, **sem cadastro e sem login**. É
decisão de produto: adoção é o risco número um. As defesas compensam isso:

- token aleatório de 128 bits (`GeradorDeToken.seguro()`), nunca sequencial
- o link do fornecedor expira no prazo da cotação, sem exceção, e encerra
  quando a cotação vira pedido. O da contagem encerra no envio do funcionário
  (ou quando a contagem fecha)
- HTTPS obrigatório e limite de requisições por token (camada web)
- o que cada página mostra é um tipo próprio — `CotacaoParaResponder`,
  `ListaParaContar` — e o tipo é a fronteira. O fornecedor vê só os itens
  dele, sem total, sem estoque e sem preço de outro fornecedor. O funcionário
  vê só a lista dele, sem consumo e sem preço

O envio é link `wa.me` pré-preenchido: o responsável confere e toca em enviar.

## Dados

Os dados ficam na nuvem — é o SaaS. Em troca:

- **toda tabela tem `estabelecimento_id` desde a V1**, e toda consulta filtra
  por ele. Um restaurante nunca vê dado de outro. O estabelecimento vem do
  usuário logado; nas páginas por link, vem do token
- o banco guarda isso sozinho, além do código: toda referência entre tabelas
  é composta, começando por `estabelecimento_id` (uma linha não aponta para dado
  de outro restaurante); `item`, `fornecedor` e `funcionario` têm gatilho que
  barra `DELETE`; dinheiro e quantidade são `numeric`; no máximo uma contagem
  aberta e uma cotação em andamento por restaurante; token de link e e-mail
  são únicos no sistema inteiro
- contagem, cotação e pedido são lidos e gravados inteiros, e a leitura trava
  a linha-raiz (`for update`): dois funcionários enviando, ou dois fornecedores
  respondendo, ao mesmo tempo se enfileiram em vez de um sobrescrever o outro.
  Por isso a transação nunca é `readOnly`
- estoque, consumo, histórico de preços e totais do restaurante só aparecem
  para o restaurante
- telefone de funcionário e fornecedor é dado pessoal (LGPD): serve para o
  WhatsApp e mais nada

## Testes

Foco em `orcamix-domain` e `orcamix-application`. A UI não se testa.

As duas regras acima levam teste parametrizado com tabela de casos, incluindo
todas as bordas listadas. Teste que só confirma o caminho feliz não conta.

Os casos de uso são testados com `BancoEmMemoria`, que guarda **cópias** das
entidades: esquecer o `save()` faz o teste falhar. `FluxoDaSemanaTest` percorre
a semana inteira de ponta a ponta.

Persistência se testa contra PostgreSQL de verdade, não H2: o próprio teste
sobe um PostgreSQL embutido (binário num jar, sem instalar nada). Os testes dos
casos de uso de `orcamix-application` rodam de novo ali, sobre o banco de
verdade — o `Cenario` troca o banco em memória pelo PostgreSQL (`FabricaDeBanco`,
registrada em `META-INF/services`). Teste novo de caso de uso, portanto, já vale
para os dois bancos.

`mvnw clean verify` tem que passar antes de qualquer commit.

## Migrations

Flyway desde a V1, sem exceção. O cliente vai estar na versão 1.3 com dados
reais quando a 1.4 sair. Sem migration versionada, atualizar vira perda de
dados — e aí você perde o cliente e as indicações dele junto.

Backup diário com cópia fora da AWS (hoje o `deploy/backup.sh`; com banco
gerenciado, também o do provedor), e backup antes de toda migration em
produção.

## O que nunca fazer

- anotar classe de `orcamix-domain` com `@Entity`, `@Component` ou qualquer
  anotação de framework
- usar `double` ou `float` para dinheiro
- apagar linha de `Item`, `Fornecedor` ou `Funcionario`
- API não oficial do WhatsApp
- exigir cadastro ou login do fornecedor ou do funcionário na página do link
- mostrar ao fornecedor ou ao funcionário estoque, consumo, totais ou preço de
  outro fornecedor
- consulta sem filtro de `estabelecimento_id`
- token de link sequencial ou previsível
- guardar senha em texto, ou login e cadastro sem captcha e sem limite de
  tentativas
- usar recurso exclusivo de um provedor (da AWS inclusive): o OrçaFood tem
  que subir em outro lugar só trocando a configuração
- mostrar ao funcionário, depois do envio, a lista ou o que ele contou
- mostrar stacktrace para o usuário
- rodar migration em produção sem backup

## Comandos

```
mvnw clean verify                 build completo com testes
mvnw -pl orcamix-domain test      só as regras de negócio
mvnw -pl orcamix-persistence -am verify   persistência, com os casos de uso sobre PostgreSQL
```

Maven Wrapper: não precisa de Maven instalado, só `JAVA_HOME` apontando
para um JDK 21.

## Estado atual

`orcamix-domain` e `orcamix-application` completos para a fase 1:

- cadastro de itens, fornecedores e funcionários
- contagem, direta ou dividida em listas por funcionário, com revisão
- rodada de cotação, links e as duas páginas públicas (`PaginaDeContagem`,
  `PaginaDeCotacao`)
- painel de comparação com totais e trocas
- pedidos e mensagens do WhatsApp

- contas: `AdministracaoDeContas` (criar conta e redefinir senha, por comando)
  e `Autenticacao` (login por e-mail e senha)
- vários restaurantes: todo caso de uso e todo repositório recebe o
  `EstabelecimentoId`; as páginas por link descobrem o restaurante pelo token
  (`NoEstabelecimento`). `IsolamentoEntreRestaurantesTest` prova que um não
  alcança dado do outro

`orcamix-persistence` completo:

- schema `V1__schema_inicial.sql` (Flyway) e um repositório para cada porta
  (`PersistenciaJdbc` monta todos; `TransactionRunnerSpring` é a transação)
- testes sobre PostgreSQL de verdade: os casos de uso de `orcamix-application`
  rodam também ali, mais `EsquemaDoBancoTest` (o que o banco recusa sozinho),
  `FidelidadeDosRepositoriosTest` e `ConcorrenciaTest`

Trilha de auditoria (quem fez o quê e quando), em todas as camadas:

- `orcamix-domain/.../auditoria`: `Atividade`, `Autor`, `TipoDeAtividade`
- `RegistroDeAtividades` grava na mesma transação da ação; o autor vem da porta
 `SessaoAtual` (na web, `SessaoDoSpring`), nunca do formulário. Telefone, e-mail
 e texto livre entram só como "alterado": a trilha não se apaga
- `V2__trilha_de_auditoria.sql`: a tabela `atividade` só cresce (gatilho barra
 `UPDATE` e `DELETE`)
- tela Histórico (`/historico`) e planilha (`/historico.csv`, protegida contra
 fórmula do Excel); baixar a planilha também fica registrado

Correções da semana fora do roteiro: cancelar a cotação sem gerar pedido
(`CANCELADA`, `V3`), prorrogar o prazo, o restaurante lançar os preços de quem
respondeu pelo WhatsApp, reabrir a contagem fechada enquanto não há cotação, e
cadastrar itens colando da planilha (tudo ou nada, nome repetido é pulado).

Segurança na web: limite das páginas por link por IP **e** por token; sessão
aberta cai quando a senha é redefinida ou o usuário é desativado; número
ambíguo como "1.000" é recusado, nunca adivinhado; telefone e e-mail não vão
para o log; erro barrado antes do controller também sai em português com código.

`orcamix-web` com o front redesenhado: menu lateral, branco e azul por padrão,
tema escuro num botão do menu (a escolha fica no navegador), ícones SVG, confirmação antes de ação irreversível, tabelas que viram
cartões no celular. Página por link nunca leva o menu do restaurante, mesmo com
alguém logado no navegador.

Deploy pronto em `deploy/` (Docker: PostgreSQL, aplicação e Caddy com HTTPS):
migrations na subida, `atualizar.sh` faz backup antes de toda atualização e
volta para a versão anterior se a nova não ficar saudável; `backup.sh` diário,
com cópia criptografada fora da VM e alerta se falhar.

Landing pública (`/`), cadastro e checkout Mercado Pago (`/assinar`), webhook
e `V4__assinatura.sql`. Conta do comando de administração segue sem assinatura.

Acesso pela assinatura: `AcessoDaConta` (application) decide se o restaurante usa as
telas; `FiltroDeAssinatura` (web) manda quem está bloqueado para `/conta-inativa`
(PAG-04 a PAG-06). Conta sem assinatura (a do João, criada por comando) e assinatura
autorizada passam; pendente passa por 2 dias; pausada e cancelada ficam de fora.
Nada é apagado e os links de funcionário e fornecedor seguem valendo. `/termos` e
`/privacidade` e `/reembolso` são públicos, e o cadastro exige o aceite, gravado em
`assinatura` com a data e a versão dos textos (`TextosLegais`: mudou um dos três textos,
mude a data lá). Quem vende vem de `orcamix.empresa.*` (razão social, CNPJ, endereço,
encarregado): **sem os três primeiros o cadastro público `/assinar` fica fechado** e as
páginas mostram só a KVM System; com eles preenchidos e sem token do Mercado Pago a
aplicação não sobe. `deploy/monitorar.sh` avisa (healthchecks.io) quando o site cai.
Acessibilidade revisada em 24/10/2026 (WCAG 2.1 AA): foco visível, contraste, landmarks,
grupos com legenda nas páginas por link, anúncio das trocas do htmx.

Tela inicial com os números em reais (`IndicadoresDaSemana`, regra em
`orcamix-domain/.../indicadores`): valor do estoque (última contagem × último
preço praticado), economia sobre a compra anterior (só os mesmos itens, pela
quantidade comprada agora) e total da última compra. O histórico fica só no menu.

Importar planilha (`.xlsx` ou `.csv`) na tela de itens: `LeitorDePlanilha` e
`AnaliseDePlanilha` (web) acham as colunas pelo título e deduzem a unidade; a
prévia mostra o que entra e o que fica de fora; `ImportacaoDePlanilha` cadastra
os novos e lança as quantidades na contagem aberta, numa transação. Quantidade
com unidade diferente do cadastro não entra.

Próximos, para o MVP do João, nesta ordem:
1. pôr no ar na EC2 da AWS (plano Paid com crédito Free Tier, domínio,
   captcha, token Mercado Pago, backup fora da VM e alerta) — passo a passo
   em `contexto/02-falta.md`
2. o João usar uma semana de verdade; o que vier dele entra antes do e-mail
   (confirmação e "esqueci senha")
