# Migração: assinatura pública → licença com implementação

Decidido em 31/10/2026. Substitui o cadastro público com Mercado Pago pela
venda com implementação obrigatória: a KVM confere o pagamento, cria a conta e
entrega o acesso.

**Nada é apagado.** A máquina da assinatura vira a máquina da licença, e o
caminho de volta é trocar uma propriedade — se em duas semanas a venda
assistida não andar, o checkout público volta sem reescrever nada.

---

## O que já existe e vai ser reaproveitado

| Peça existente | Papel no modelo novo |
| --- | --- |
| `AcessoDaConta` | continua sendo o **único** portão de acesso às telas |
| Tabela `assinatura` | passa a guardar a licença (plano `LICENCA`) |
| `StatusDaAssinatura` | `AUTORIZADA` = licença em dia; `PAUSADA`/`CANCELADA` = inadimplente |
| `AdministracaoDeContas.criarConta` | passa a ser a porta de entrada de todo cliente |
| `ComandoDeAdministracao` | ganha os dados do contrato |
| `assinar-fechado.html` | vira a página de contato comercial |
| `FiltroDeAssinatura` | inalterado |

A arquitetura já estava pronta para isso: o portão de acesso nunca soube quem
autoriza, só se está autorizado. Muda a origem da autorização — Mercado Pago
sai, você entra.

---

## As cinco mudanças, em ordem

### 1. Modo de venda (`orcamix-web`)

Em `PropriedadesOrcaMix`, um registro novo:

```java
public record Venda(@DefaultValue("LICENCA") String modo) {
    public boolean assinaturaPublica() {
        return "ASSINATURA".equalsIgnoreCase(modo);
    }
}
```

Fica em `orcamix-web` porque é configuração de ambiente, não regra de negócio —
o domínio não precisa saber como a venda acontece.

Efeito em três lugares:

- `AssinarController.formulario`: se não é assinatura pública, devolve
  `assinar-fechado` (já existe) — agora com texto de contato comercial
- `AssinarController.iniciar`: recusa o POST, redirecionando para `/assinar`
- `WebhookMercadoPagoController`: responde 404 quando o modo é licença

### 2. Migration `V6__licenca.sql` (`orcamix-persistence`)

```sql
-- Licença vendida com implementação: a autorização vem da KVM, não do provedor
alter table assinatura drop constraint assinatura_plano_check;
alter table assinatura add constraint assinatura_plano_check
    check (plano in ('MENSAL', 'ANUAL', 'LICENCA'));

alter table assinatura add column contrato        text;
alter table assinatura add column valor_implementacao numeric(12, 2)
    check (valor_implementacao is null or valor_implementacao >= 0);
alter table assinatura add column autorizada_por  text;
```

`id_externo` continua `not null unique`: no modelo novo ele recebe o número do
contrato, que também é único. Isso evita mexer na constraint e mantém o
histórico coerente.

Nenhum arquivo de migration existente é tocado — mudar um muda o checksum e o
Flyway recusa subir.

### 3. O comando de administração cria a licença (`orcamix-application` + `orcamix-web`)

`AdministracaoDeContas` ganha um método que cria conta **e** licença na mesma
transação, recebendo o que veio do contrato assinado:

```
criarContaComLicenca(nomeDoRestaurante, fuso, nomeDoUsuario, email, senha,
                     numeroDoContrato, valorDaManutencao, valorDaImplementacao,
                     aceiteEm, versaoDosTextos, autorizadaPor)
```

Fica em `orcamix-application` porque é caso de uso, e usa as portas que já
existem (`AssinaturaRepository`, `TransactionRunner`). O domínio não muda.

O `ComandoDeAdministracao` ganha os parâmetros correspondentes e imprime o
texto de entrega com e-mail e senha provisória.

### 4. Landing e páginas legais (`orcamix-web`)

- a landing troca preço e botão "Assinar" por "Falar com a KVM System", com
  WhatsApp e e-mail
- `/reembolso` deixa de falar em arrependimento de compra online (CDC art. 49,
  que vale para compra pela internet) e passa a apontar para o contrato
- `/termos` e `/privacidade` continuam públicos e valendo

### 5. Aceite dos termos — **ponto que precisa da sua decisão**

Hoje o aceite é gravado no cadastro público, com data e versão dos textos
(`V5__aceite_dos_termos.sql`). Sem cadastro público, ninguém clica em nada.

O aceite passa a vir do **contrato assinado**, e o comando grava a data da
assinatura e a versão dos textos vigente naquele dia. Isso mantém o registro
exigido pela LGPD e pelo histórico.

**O que depende de você:** o contrato de prestação de serviços precisa
referenciar os três textos (termos, privacidade, reembolso) com a data da
versão. Se o contrato não mencionar, o aceite fica sem base e o registro no
banco não prova nada.

---

## O que NÃO muda

- `orcamix-domain` — nenhuma linha. A licença é assunto de aplicação, não de
  domínio
- `FiltroDeAssinatura`, `AcessoDaConta` e a carência de 2 dias
- `MercadoPagoCobranca` e o webhook continuam no código, desligados por
  configuração
- A conta do João, que não tem linha em `assinatura`, segue liberada

---

## Testes que precisam acompanhar

| Teste | O que muda |
| --- | --- |
| `LandingEAssinarWebTest` | passa a esperar a página de contato no modo licença |
| `AssinaturaBloqueiaWebTest` | ganha o caso do plano `LICENCA` |
| `AcessoDaContaTest` | licença `AUTORIZADA` libera; `PAUSADA` bloqueia |
| `ComandoDeAdministracaoTest` | criar conta com licença grava as duas linhas |
| novo: `CriarContaComLicencaTest` | aceite gravado com data e versão do contrato |

`mvnw clean verify` tem que passar antes do commit, como sempre.

---

## Ordem de execução

1. `V6__licenca.sql` e o `PropriedadesOrcaMix.Venda` — são independentes e não
   quebram nada
2. Fechar o cadastro público nos três pontos
3. `criarContaComLicenca` e o comando
4. Landing e `/reembolso`
5. Testes

Entre 3 e 4 o sistema já está vendável pelo modelo novo. O passo 4 é vitrine.

---

## O risco que eu não consigo medir daqui

Não consegui compilar nesta sessão: o Maven Central está bloqueado no ambiente.
Tudo acima foi escrito lendo o código, não rodando. Rode `mvnw clean verify`
depois do passo 1 e de novo depois do passo 3 — se algo não encaixar, é nesses
dois pontos.
