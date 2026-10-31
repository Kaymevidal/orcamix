# Os dois cadastros: restaurante e fornecedor

Decidido em 31/10/2026. O OrçaFood deixa de ser o sistema do restaurante com um
anexo para o fornecedor e passa a ter **dois cadastros de primeira classe**.

---

## A mudança, em uma frase

O catálogo deixa de ser do restaurante e passa a ser do fornecedor.

Hoje, cada restaurante tem a sua lista de fornecedores e os preços deles, dentro
do `estabelecimento_id` dele. No modelo novo, o fornecedor é uma conta na
plataforma, com um catálogo só, que **todos** os restaurantes enxergam.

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
