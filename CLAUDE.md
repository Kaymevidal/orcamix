# CLAUDE.md

Instruções de projeto. Leia antes de escrever qualquer código.

## O que é

Sistema de compras e cotação para restaurantes. Roda localmente na máquina do
cliente (JavaFX + Spring Boot embarcado + SQLite) e conversa com um serviço
mínimo na nuvem — o Relay — que hospeda a cotação aberta para o fornecedor
preencher pelo celular.

Fluxo da semana: contagem de estoque → cálculo da necessidade → rodada de
cotação agrupada por fornecedor → link único por fornecedor → comparação de
preços → pedido enviado pelo WhatsApp.

Não é um projeto de uma entrega só. Vai ser vendido para outros
estabelecimentos, com licença, instalador e atualização automática. As decisões
de estrutura aqui existem por causa disso.

## Regra número um

`compras-domain` não importa Spring. Não importa JPA. Não importa JavaFX.
Java puro, e só.

Isso não é estilo. É o que permite trocar a interface, o banco ou o framework
sem reescrever a regra de negócio. Toda vez que anotar uma entidade de domínio
com `@Entity` parecer uma economia de vinte minutos, é esse o momento em que o
produto deixa de ser portável.

Entidade de domínio e entidade JPA são classes diferentes, em módulos
diferentes, com um mapper entre elas. Sempre.

## Estrutura

Maven multi-módulo. Grupo: `br.com.kvmsystem.compras`.

```
compras-parent
├── compras-domain       entidades e regras. Java puro, zero dependência de framework
├── compras-application  casos de uso e portas (interfaces). Depende só de domain
├── compras-persistence  JPA sobre SQLite. Implementa as portas de application
├── compras-relay        cliente HTTP do Relay. Implementa as portas de application
├── compras-licensing    validação da licença assinada. Implementa as portas de application
└── compras-desktop      JavaFX + contexto Spring. Monta tudo na inicialização
```

Direção da dependência: sempre para dentro. Os adaptadores dependem de
`application`, que depende de `domain`. `domain` não depende de ninguém.

Antes de criar uma classe nova, diga em qual módulo ela vai e por quê. Se a
resposta não for óbvia, provavelmente ela está no lugar errado.

## Stack

| Peça | Escolha |
| --- | --- |
| Java | 21 LTS |
| UI | JavaFX 21 |
| Container | Spring Boot 3.x, `WebApplicationType.NONE` |
| Banco | SQLite via `hibernate-community-dialects` |
| Migrations | Flyway, desde a V1 |
| Testes | JUnit 5 + AssertJ |
| Build | Maven |
| Empacotamento | `jpackage`, com JRE embutido |

Nada de Docker na máquina do cliente. Nada de "instale o Java antes".

## Convenções

**Idioma.** O domínio fala português, porque é a linguagem do negócio:
`Item`, `Fornecedor`, `Cotacao`, `calcularNecessidade()`. Sem acento em
identificador. Infraestrutura fala inglês: `ItemRepository`,
`CotacaoRelayClient`, `findByAtivoTrue`.

**Dinheiro é sempre `BigDecimal`.** Nunca `double`, nunca `float`. Ponto
flutuante gera centavos fantasma que o cliente enxerga antes de você.

**Unidade é enum**, nunca texto livre: `KG`, `UN`, `CX`, `L`, `MACO`. Se um item
entra como "kg" e outro como "Kg", a comparação de preço por unidade quebra em
silêncio.

**`Item` e `Fornecedor` nunca são apagados**, só marcados `ativo = false`.
Apagar quebra a referência do histórico e dos pedidos antigos.

**Erro nunca vira stacktrace na tela.** Diálogo em português, o que fazer, um
código curto e um botão para copiar os detalhes. Log em arquivo rotativo de 30
dias. O suporte é remoto e depende inteiramente disso.

## As duas regras que não podem errar

Vivem em `compras-domain`. São as únicas partes do projeto onde cobertura de
teste não é negociável, porque se errarem o cliente compra errado.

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

## Testes

Foco em `compras-domain` e `compras-application`. A UI não se testa.

As duas regras acima levam teste parametrizado com tabela de casos, incluindo
todas as bordas listadas. Teste que só confirma o caminho feliz não conta.

`mvn clean verify` tem que passar antes de qualquer commit.

## Migrations

Flyway desde a V1, sem exceção. O cliente vai estar na versão 1.3 com dados
reais quando a 1.4 sair. Sem migration versionada, atualizar vira perda de
dados — e aí você perde o cliente e as indicações dele junto.

Antes de toda migration o programa copia o banco para
`backups/compras-AAAA-MM-DD.db` e mantém os últimos 30. São quinze linhas de
código e é o que salva o projeto quando o HD do restaurante morrer.

## Relay

A Estação **sempre** inicia a conexão. O Relay nunca chama a Estação. Isso
significa nenhuma porta aberta no cliente e nenhuma configuração de rede na
instalação.

Sobe para a nuvem: descrição do item, unidade, quantidade, nome e telefone do
fornecedor, prazo e o preço informado.

Nunca sai da máquina do cliente: estoque, consumo semanal, histórico de preços,
custo, margem e qualquer número financeiro do estabelecimento.

Totais são só do restaurante. A página do fornecedor mostra os itens dele para
preencher preço e disponibilidade, sem total e sem comparação com outros
fornecedores.

Se o Relay estiver fora do ar, o programa continua funcionando. Só a coleta
automática de preços pausa.

## O que nunca fazer

- anotar classe de `compras-domain` com `@Entity`, `@Component` ou qualquer
  anotação de framework
- usar `double` ou `float` para dinheiro
- apagar linha de `Item` ou `Fornecedor`
- API não oficial do WhatsApp. O envio é link `wa.me` pré-preenchido, o usuário
  confere e clica em enviar
- exigir cadastro ou login do fornecedor na página de cotação. Isso mata a
  adoção, que é o risco número um do produto
- mostrar stacktrace para o usuário
- criar migration sem o backup anterior
- aplicar atualização com cotação aberta

## Comandos

```
mvnw clean verify                      build completo com testes
mvnw -pl compras-domain test           só as regras de negócio
mvnw -pl compras-desktop javafx:run    roda a aplicação
```

Maven Wrapper: não precisa de Maven instalado, só `JAVA_HOME` apontando
para um JDK 21.

## Estado atual

`compras-domain` completo para o protótipo: cadastro, as duas regras com os
totais, e as entidades com ciclo de vida (`Contagem`, `Cotacao`, `Pedido`,
`HistoricoPreco`).

`compras-application` completo para o protótipo: um caso de uso por etapa da
semana (`CadastroDeItens`, `CadastroDeFornecedores`, `ContagemDeEstoque`,
`RodadaDeCotacao`, `PainelDeComparacao`, `FechamentoDePedidos`), as portas
que os adaptadores implementam (`port/`) e o catálogo de erros para o usuário
(`erro/Erro`). Os testes usam `BancoEmMemoria` e `RelayFalso`; o
`FluxoDaSemanaTest` percorre a semana inteira de ponta a ponta.

O enforcer barra dependência de framework nos dois módulos. Os demais módulos
ainda não existem — entram no `pom.xml` do parent quando tiverem código.

Ordem de construção: `compras-domain` primeiro (é Java puro, testável, e não
depende de aprender JavaFX), depois `compras-application`, depois
`compras-persistence`. A interface vem por último — é onde se corta escopo sem
perder arquitetura.
