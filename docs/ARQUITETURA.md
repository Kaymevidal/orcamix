# Arquitetura e decisões técnicas

Este documento registra as decisões de estrutura do OrçaFood e o porquê de cada uma.
Ele é a referência para quem for escrever código no projeto.

## Regra número um

`orcamix-domain` não importa Spring. Não importa JPA. Não importa nada de web.
Java puro, e só.

Isso não é estilo. É o que permite trocar a interface, o banco ou o framework sem
reescrever a regra de negócio — e foi exatamente o que permitiu trocar a versão desktop
original pela web sem jogar fora nenhuma regra. Toda vez que anotar uma entidade de
domínio para o banco parecer uma economia de vinte minutos, é esse o momento em que o
produto deixa de ser portável.

O domínio e o banco ficam em módulos diferentes: o SQL e o mapeamento entre linha e
entidade moram em `orcamix-persistence`, e o domínio nem sabe que existe tabela.

A regra é verificada pelo `maven-enforcer-plugin`, não pela disciplina de quem escreve:
`orcamix-domain/pom.xml` bane qualquer dependência de escopo `compile`, `runtime`,
`provided` ou `system`. `orcamix-application/pom.xml` restringe o módulo a depender
apenas de `orcamix-domain`. Violar isso quebra o build.

## Módulos

```
orcamix-parent
├── orcamix-domain       entidades e regras. Java puro
├── orcamix-application  casos de uso e portas (interfaces). Depende só de domain
├── orcamix-persistence  PostgreSQL + Flyway, SQL explícito (Spring JDBC)
└── orcamix-web          Spring Boot web. Monta tudo
```

Direção da dependência: sempre para dentro. Os adaptadores dependem de `application`,
que depende de `domain`. `domain` não depende de ninguém.

Antes de criar uma classe nova, defina em qual módulo ela vai e por quê. Se a resposta
não for óbvia, provavelmente ela está no lugar errado.

## Nome do produto e identificadores

O produto se chama **OrçaFood** (antes OrçaMix). O nome novo vale para tudo que o usuário
lê: landing, telas, mensagens, cobrança, documentação.

Os identificadores técnicos seguem `orcamix`: pacote Java, módulos Maven, variáveis
`ORCAMIX_*`, nome do banco, containers e a chave `orcamix-tema` do navegador. Renomear
quebraria o servidor e o banco já migrados sem nenhum ganho para o usuário.

Os comentários das migrations do Flyway também ficam como estão: mudar o arquivo muda o
checksum e o Flyway recusa subir.

## Convenções de código

**Idioma.** O domínio fala português, porque é a linguagem do negócio: `Item`,
`Fornecedor`, `Cotacao`, `calcularNecessidade()`. Sem acento em identificador.
Infraestrutura fala inglês: `ItemRepository`, `TransactionRunner`, `findByAtivoTrue`.

**Dinheiro é sempre `BigDecimal`.** Nunca `double`, nunca `float`. Ponto flutuante gera
centavos fantasma que o cliente enxerga antes de você. No banco, `numeric` — nunca `real`
nem `double precision`.

**Unidade é enum**, nunca texto livre: `KG`, `UN`, `CX`, `L`, `MACO`. Se um item entra
como "kg" e outro como "Kg", a comparação de preço por unidade quebra em silêncio.

**`Item`, `Fornecedor` e `Funcionario` nunca são apagados**, só marcados `ativo = false`.
Apagar quebra a referência do histórico, das contagens e dos pedidos antigos. O banco
reforça isso com gatilho que barra `DELETE`.

**Erro nunca vira stacktrace na tela.** Mensagem em português, o que fazer e um código
curto — o catálogo está em `orcamix-application/.../erro/Erro`. Os erros `LNK` aparecem
para quem entra por link e falam com o funcionário ou o fornecedor, não com o restaurante.
O suporte é remoto e depende disso.

## As duas regras que não podem errar

Vivem em `orcamix-domain`. São as partes onde cobertura de teste não é negociável, porque
se errarem o cliente compra errado.

### Quanto comprar

```
quantidadeAComprar = max(0, consumoSemanal - estoqueContado)
```

arredondado para cima até o múltiplo da `embalagemMinima` do fornecedor.

Bordas que precisam de teste:

- estoque maior que o consumo devolve zero, nunca negativo
- item sem contagem na rodada **não entra na cotação**, e a tela avisa quantos ficaram de
  fora. Comprar o consumo inteiro de um item não contado é pior que não comprar
- pedir 2,3 caixas não existe: sempre sobe para a embalagem

### De quem comprar

Entre os fornecedores que responderam e marcaram o item como disponível, vence o menor
preço unitário. Em empate, vence quem já ganhou mais itens na mesma rodada — isso reduz o
número de pedidos separados.

Três coisas que o algoritmo não decide sozinho:

- **pedido mínimo**: espalhar um item para cada um de oito fornecedores faz com que
  nenhum entregue. O sistema mostra o total por fornecedor e deixa o usuário consolidar
- **fornecedor que não respondeu**: usa o último preço praticado, exibido como *estimado*
  e nunca como *cotado*
- **o usuário sobrescreve qualquer escolha com um clique.** Prazo de entrega, qualidade e
  relacionamento não estão na tabela de preço

O painel sempre mostra o preço por unidade **e** o total: total da compra, total da
resposta de cada fornecedor, quanto cada um está acima do melhor preço, o pedido que vai
para cada um e quanto cada troca do usuário custa a mais ou a menos. Quando o menor preço
por unidade não é o menor total da linha (embalagem maior obriga a levar mais), o painel
avisa a economia de trocar — mas não troca sozinho, porque a unidade a mais pode servir na
semana seguinte.

## Contas e login

- Login por e-mail e senha. Senha guardada só como hash forte, nunca em texto; mínimo de
  8 caracteres
- Captcha e limite de tentativas (por IP e por e-mail) no login
- Mensagem de erro que não revela quem tem conta: "e-mail ou senha incorretos"
- Sessão em cookie `HttpOnly`, `Secure` e `SameSite`, só por HTTPS
- Cada conta é um estabelecimento. Começa com um usuário, mas o banco já nasce com vários
  usuários por estabelecimento, para convidar sócio ou gerente depois sem mudar a estrutura
- Sessão aberta cai quando a senha é redefinida ou o usuário é desativado
- **Funcionário e fornecedor nunca têm login**

## Links públicos

Funcionário e fornecedor entram por link, sem cadastro e sem login. É decisão de produto:
adoção é o risco número um. As defesas que compensam isso:

- token aleatório de 128 bits (`GeradorDeToken.seguro()`), nunca sequencial
- o link do fornecedor expira no prazo da cotação e encerra quando a cotação vira pedido.
  O da contagem encerra no envio do funcionário ou quando a contagem fecha
- HTTPS obrigatório e limite de requisições por IP **e** por token
- o que cada página mostra é um tipo próprio — `CotacaoParaResponder`, `ListaParaContar` —
  e o tipo é a fronteira. O fornecedor vê só os itens dele, sem total, sem estoque e sem
  preço de outro fornecedor. O funcionário vê só a lista dele, sem consumo e sem preço
- página por link nunca carrega o menu do restaurante, mesmo com alguém logado no navegador

O envio é link `wa.me` pré-preenchido: o responsável confere e toca em enviar. Nunca API
não oficial do WhatsApp.

## Contagem por funcionário

- O responsável escolhe os itens de cada funcionário. **Cada item vai para uma lista só**
  na mesma contagem: nunca duas quantidades para o mesmo item
- O funcionário vê só os itens da lista dele, na ordem do estoque (por local, depois por nome)
- **O link vale para um envio só.** Enviou, o link fecha: a página só agradece, não mostra
  mais os itens nem o que ele digitou. Os números ficam só na conta do restaurante
- Quantidade de funcionário só entra na contagem quando o responsável aceita. Se ele pedir
  recontagem, a lista volta vazia com um link novo, e o antigo deixa de valer
- Não fecha a contagem com lista esperando revisão — seria jogar fora uma contagem feita.
  Lista que o funcionário nunca enviou não impede: os itens ficam sem contagem e fora da cotação

## Isolamento entre estabelecimentos

Os dados ficam na nuvem, então o isolamento é garantido em duas camadas:

- **toda tabela tem `estabelecimento_id` desde a V1**, e toda consulta filtra por ele. O
  estabelecimento vem do usuário logado; nas páginas por link, vem do token
- o banco guarda isso sozinho, além do código: toda referência entre tabelas é composta,
  começando por `estabelecimento_id`, de modo que uma linha não consegue apontar para dado
  de outro restaurante. Token de link e e-mail são únicos no sistema inteiro. No máximo uma
  contagem aberta e uma cotação em andamento por restaurante

`IsolamentoEntreRestaurantesTest` prova que um estabelecimento não alcança dado do outro.

## Concorrência e transações

Contagem, cotação e pedido são lidos e gravados inteiros, e a leitura trava a linha-raiz
(`for update`): dois funcionários enviando, ou dois fornecedores respondendo ao mesmo
tempo, se enfileiram em vez de um sobrescrever o outro. Por isso a transação nunca é
`readOnly`.

## Trilha de auditoria

Em todas as camadas:

- `orcamix-domain/.../auditoria`: `Atividade`, `Autor`, `TipoDeAtividade`
- `RegistroDeAtividades` grava na mesma transação da ação. O autor vem da porta
  `SessaoAtual`, nunca do formulário
- `V2__trilha_de_auditoria.sql`: a tabela `atividade` só cresce — gatilho barra `UPDATE` e
  `DELETE`
- Telefone, e-mail e texto livre entram só como "alterado": a trilha não guarda o conteúdo
  e não se apaga
- Tela `/historico` e exportação `/historico.csv`, protegida contra injeção de fórmula no
  Excel. Baixar a planilha também fica registrado

## Dados pessoais (LGPD)

- Estoque, consumo, histórico de preços e totais só aparecem para o restaurante
- Telefone de funcionário e fornecedor serve para o WhatsApp e mais nada
- Telefone e e-mail não vão para o log
- O aceite dos termos é gravado com data e versão do texto (`TextosLegais`, `V5`)

## Testes

Foco em `orcamix-domain` e `orcamix-application`. A UI não se testa.

As duas regras acima levam teste parametrizado com tabela de casos, incluindo todas as
bordas listadas. Teste que só confirma o caminho feliz não conta.

Os casos de uso são testados com `BancoEmMemoria`, que guarda **cópias** das entidades:
esquecer o `save()` faz o teste falhar. `FluxoDaSemanaTest` percorre a semana inteira de
ponta a ponta.

Persistência se testa contra PostgreSQL de verdade, não H2: o próprio teste sobe um
PostgreSQL embutido (binário num jar, sem instalar nada). Os casos de uso de
`orcamix-application` rodam de novo ali, sobre o banco de verdade — o `Cenario` troca o
banco em memória pelo PostgreSQL (`FabricaDeBanco`, registrada em `META-INF/services`).
Teste novo de caso de uso, portanto, já vale para os dois bancos.

`./mvnw clean verify` tem que passar antes de qualquer commit.

## Migrations

Flyway desde a V1, sem exceção. O cliente vai estar na versão 1.3 com dados reais quando a
1.4 sair. Sem migration versionada, atualizar vira perda de dados.

Backup diário com cópia fora do servidor, e backup antes de toda migration em produção.

## Portabilidade

Nada que prenda a um provedor: PostgreSQL padrão, aplicação empacotada como um jar comum
no Docker, envio de e-mail por SMTP e backup fora da infraestrutura principal. Mudar de
hospedagem tem que ser troca de configuração, não reescrita.

## O que nunca fazer

- anotar classe de `orcamix-domain` com `@Entity`, `@Component` ou qualquer anotação de framework
- usar `double` ou `float` para dinheiro
- apagar linha de `Item`, `Fornecedor` ou `Funcionario`
- usar API não oficial do WhatsApp
- exigir cadastro ou login do fornecedor ou do funcionário na página do link
- mostrar ao fornecedor ou ao funcionário estoque, consumo, totais ou preço de outro fornecedor
- consulta sem filtro de `estabelecimento_id`
- token de link sequencial ou previsível
- guardar senha em texto, ou login e cadastro sem captcha e sem limite de tentativas
- usar recurso exclusivo de um provedor de nuvem
- mostrar ao funcionário, depois do envio, a lista ou o que ele contou
- mostrar stacktrace para o usuário
- rodar migration em produção sem backup
