# Os dois cadastros: restaurante e fornecedor

Decidido em 31/10/2026. O OrçaFood deixa de ser o sistema do restaurante com um
anexo para o fornecedor e passa a ter **dois cadastros de primeira classe**.

---

## A mudança, em uma frase

O fornecedor ganha um catálogo próprio, que todos os restaurantes veem —
sem tirar do restaurante a possibilidade de cotar por link com quem não tem conta.

Hoje, cada restaurante tem a sua lista de fornecedores e os preços deles, dentro
do `estabelecimento_id` dele. No modelo novo, o fornecedor é uma conta na
plataforma, com um catálogo só, que **todos** os restaurantes enxergam.

---

---

## As duas portas do fornecedor (decidido em 31/10, à noite)

O fornecedor entra no OrçaFood por uma de duas portas, e **as duas continuam
existindo**. Não é uma substituindo a outra: é o restaurante escolhendo caso a
caso, porque ele conhece os fornecedores dele.

### Porta 1 — formulário por link (o que já existe, e continua)

O restaurante cadastra o fornecedor na agenda dele, a rodada de cotação gera um
link, e o fornecedor responde a página sem cadastro e sem login. É o fluxo
inteiro que já está no repositório e testado.

Essa porta é a que **não pode morrer**, por três motivos:

1. **Adoção.** A maior parte dos fornecedores de um restaurante pequeno não vai
   criar conta em sistema nenhum. Exigir conta é perder a cotação.
2. **É o que faz o produto funcionar no primeiro dia.** O João liga o OrçaFood
   na segunda-feira com os fornecedores que já tem, sem convencer ninguém a se
   cadastrar.
3. **Está no CLAUDE.md como regra.** "Nunca exigir cadastro ou login do
   fornecedor ou do funcionário na página do link." A regra continua valendo
   onde ela foi escrita: na página do link.

### Porta 2 — conta na plataforma (nova, opcional)

O fornecedor que quiser ganha conta própria, criada pela KVM com código de
acesso: publica o catálogo, cria promoção e recebe pedido pelo portal, sem
depender de uma rodada de cotação de ninguém.

### Por que isso não contradiz o CLAUDE.md

A proibição é de **exigir** login de quem chega pela página do link. A conta da
porta 2 é outra entrada, voluntária, e quem não cria conta continua respondendo
pelo link exatamente como hoje. O que estaria proibido — e não vamos fazer — é a
página do link passar a pedir cadastro.

### O que isso exige do código

O ponto que decide se o desenho está certo: **`Fornecedor` e `ContaDeFornecedor`
são classes diferentes, e a segunda não substitui a primeira.**

| | `Fornecedor` (porta 1) | `ContaDeFornecedor` (porta 2) |
| --- | --- | --- |
| Dono | o restaurante (`estabelecimento_id`) | ele mesmo, raiz própria |
| Como entra | link da cotação, sem login | CNPJ, e-mail, código e senha |
| Preço | responde a rodada daquele restaurante | publica catálogo para todos |
| Quem cadastra | o restaurante, em segundos | a KVM, no painel |

Um fornecedor pode existir nas duas: estar na agenda do João **e** ter conta na
plataforma. Quando isso acontecer, a tela do restaurante precisa mostrar o
vínculo em vez de dois cartões soltos — essa ligação é o campo
`conta_fornecedor_id`, opcional, na tabela `fornecedor` (nulo para quem nunca
criou conta).

Na cotação, a consequência é direta: o restaurante escolhe, por fornecedor, se
manda o link ou se usa o preço já publicado. Quem tem conta não precisa de link
nenhum; quem não tem recebe o `wa.me` como sempre.

---

## O que cada lado vê

### Restaurante

- os fornecedores **cadastrados na plataforma**, não só os dele
- a tabela de preços publicada por cada um, aberta
- as promoções no ar
- o resto do que já existe: contagem, necessidade, cotação, pedido, histórico

### Fornecedor

- o próprio catálogo: produtos, unidade e preço
- promoções que ele cria
- os pedidos que recebe, de qualquer restaurante
- nada do restaurante além do pedido: sem estoque, sem consumo, sem ficha
  técnica, sem o preço de outro fornecedor

---

## As duas decisões que definem o modelo

**1. Preço publicado é visível para todos os restaurantes cadastrados.**

É o que torna a plataforma útil no primeiro dia: o restaurante entra e já vê
preço, sem depender de rodada de cotação.

O custo: o fornecedor está expondo a tabela dele. Um concorrente que chegue por
um restaurante cadastrado consegue ver. Isso precisa estar dito, em português
claro, na hora de convidar o fornecedor — e precisa estar nos termos de uso.
Fornecedor que descobre depois não volta.

**2. A conta do fornecedor é criada pela KVM, com código de acesso.**

Mesmo formato do restaurante: CNPJ, e-mail, código e senha. O código e a senha
provisória são gerados no painel administrativo e enviados por e-mail.

O custo: cada fornecedor novo passa por você. Com vinte fornecedores por
cliente, vira trabalho recorrente. Vale rever quando houver fila.

---

## O que isso muda na estrutura

### Hoje (o que existe no repositório)

Toda tabela carrega `estabelecimento_id`, e nenhuma consulta roda sem ele. É a
regra que garante que um restaurante nunca veja dado de outro.

### O que o modelo novo exige

O fornecedor passa a ser uma raiz própria, ao lado do estabelecimento:

```
estabelecimento                      fornecedor
  itens, contagem, consumo,            catalogo (produto, unidade, preco)
  fichas, cotacoes, pedidos            promocoes
        \                             /
         \___________ pedido _______ /
                (cruza os dois lados)
```

Três consequências:

1. **`catalogo` e `promocao` não têm `estabelecimento_id`.** Eles pertencem ao
   fornecedor. A regra de isolamento continua valendo para tudo que é do
   restaurante, mas o catálogo é público por decisão de produto.
2. **`pedido` referencia os dois**: `estabelecimento_id` e `fornecedor_id`. É a
   única tabela que cruza as raízes.
3. **A sessão tem dois tipos.** Quem entra é restaurante ou fornecedor, nunca
   os dois. A tela, o menu e as consultas saem disso. Nada de uma sessão com
   "perfil" dentro: são portas diferentes.

### O que isso faz com a inteligência de compras

Melhora. O histórico de preço deixa de ser por restaurante e passa a ser da
plataforma: o radar de preço e o melhor preço ficam mais precisos a cada
fornecedor que publica, mesmo que o restaurante nunca tenha cotado com ele.

A inteligência continua sendo **só do restaurante**. O fornecedor nunca vê
comparação, posição ou preço de concorrente.

---

## Os três pontos, decididos em 31/10

**1. Visibilidade do preço.** O preço publicado fica visível para o sistema e
para os restaurantes cadastrados. Precisa estar escrito nos termos de uso do
fornecedor, em português claro — fornecedor que descobre depois não volta.

**2. Validade do preço publicado: não existe.** O preço fica valendo até o
fornecedor mudar. A tela mostra de quando ele é, e o pedido ainda passa pela
confirmação do fornecedor, que é onde um preço velho é corrigido antes de
virar nota. Essa confirmação é o que torna seguro não ter validade.

**3. Abrangência: por raio de entrega.** O fornecedor declara a cidade-base e
um raio em quilômetros; o restaurante vê quem alcança a cidade dele.

Sobre o raio, uma decisão de desenho que está no código: o domínio guarda a
**lista de cidades atendidas**, não o cálculo. Converter "80 km de
Itapetininga" em cidades exige a tabela de municípios com coordenadas, que é
dado de infraestrutura, e distância em linha reta não é estrada. A lista entra
pronta e o fornecedor ajusta na mão — é ele quem sabe onde o caminhão vai.

## Ordem sugerida

1. Fechar os três pontos acima
2. Modelar `fornecedor`, `catalogo` e `promocao` como raiz própria (migration)
3. Login do fornecedor, no mesmo formato do restaurante
4. Vitrine para o restaurante
5. Pedido cruzando os dois lados
6. Inteligência de compras sobre o histórico da plataforma

---

## Nota sobre o que já foi construído

O protótipo da noite de 30/10 (portal do fornecedor, pedidos, cinco funções de
inteligência) foi escrito com o catálogo preso ao restaurante e em arquitetura
diferente da deste repositório. **Ele serve como desenho de tela e de regra, não
como código para colar.** O que vale dele: o fluxo do pedido, as telas e as
cinco funções. O que não vale: o modelo de dados e a estrutura das classes.

---

## Estado em 31/10, fim do dia

### Pronto e rodando

`orcamix-domain`:

- `Cidade` (no pacote raiz, valor compartilhado), `AreaDeEntrega`,
  `ContaDeFornecedor`, `Catalogo`, `ItemDeCatalogo`, `Promocao`, `PrecoVigente`
- `Estabelecimento` com cidade opcional
- testes: `CatalogoTest` (13 casos, tabela com as bordas de período e mínima) e
  `AreaDeEntregaTest` (7 casos)

`orcamix-application`:

- portas `ContaDeFornecedorRepository`, `CatalogoRepository`, `SessaoDoFornecedor`
- `PortalDoFornecedor` e `VitrineDeFornecedores`
- `FornecedorNaVitrine` e `OfertaNaVitrine` como fronteira
- erros `FOR-01` a `FOR-10`
- `VitrineEPortalTest` (18 casos) sobre `PlataformaEmMemoria`

38 casos de teste, todos passando.

### Falta, em ordem

1. **Migration** `V7__plataforma_do_fornecedor.sql`: `conta_fornecedor`,
   `catalogo`, `promocao`, `area_de_entrega`, mais `estabelecimento.cidade` e
   `estabelecimento.uf`, e o `fornecedor.conta_fornecedor_id` opcional que liga
   a agenda do restaurante à conta na plataforma
2. **Repositórios JDBC** das três portas novas, e ligar as portas no `Banco` e
   no `BancoEmMemoria` — é isso que faz `VitrineEPortalTest` rodar também sobre
   PostgreSQL de verdade, como manda o CLAUDE.md
3. **Login do fornecedor** na web, no mesmo formato do restaurante (e-mail,
   senha, captcha, limite de tentativas), com sessão separada da do restaurante
4. **Telas**: portal do fornecedor e aba da vitrine no restaurante
5. **Pedido cruzando os dois lados**
6. **Criação da conta do fornecedor** no comando de administração e no painel

### Lacuna conhecida, de propósito

**A trilha de auditoria não cobre o lado do fornecedor.** A tabela `atividade`
nasceu com `estabelecimento_id` e a trilha é por restaurante; o fornecedor
publicando preço não está dentro de restaurante nenhum. Inventar metade de uma
trilha agora estragaria o desenho que já funciona.

O que existe hoje no lugar: `ItemDeCatalogo.publicadoEm` carimba a data de cada
preço, e o pedido guarda o preço do momento em que foi fechado. Para "quem
mudou o preço e quando", o caminho certo é uma tabela própria
(`historico_de_preco_publicado`), e ela entra junto com a migration do item 1.

É uma decisão que importa comercialmente: preço divergente entre tela e nota é
exatamente o tipo de discussão em que o histórico salva o cliente.
