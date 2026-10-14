# O que está feito

Build completo verde: `mvnw clean verify` → domain 184, application 123,
persistence 143, web 55 testes, 0 falhas. Tudo commitado (último: `eae9d02`).

Depois do build verde, em 2026-10-14: `FiltroDeLimiteDeLinksTest` (5 casos, sem
servlet path), `DesenvolvimentoLocal` (servidor local com PostgreSQL embutido e
conta de dev), revisão do web contra "O que nunca fazer" e correção da orientação
de proxy (`ORCAMIX_FORWARD_HEADERS=native`).

## Commitado (até `dc251d4`)

- **orcamix-domain** — entidades e as duas regras (quanto comprar, de quem comprar),
  Java puro, com testes parametrizados nas bordas.
- **orcamix-application** — casos de uso e portas: cadastro de itens/fornecedores/
  funcionários, contagem (direta ou por listas de funcionário, com revisão),
  rodada de cotação, links e páginas públicas (`PaginaDeContagem`, `PaginaDeCotacao`),
  painel de comparação com totais e trocas, pedidos e mensagens `wa.me`,
  contas (`AdministracaoDeContas`, `Autenticacao`), multi-restaurante
  (`EstabelecimentoId` em tudo, `NoEstabelecimento` nas páginas por link),
  `FluxoDaSemanaTest`, `IsolamentoEntreRestaurantesTest`.
- **orcamix-persistence** — `V1__schema_inicial.sql` (Flyway), um repositório JDBC
  por porta, `PersistenciaJdbc`, `TransactionRunnerSpring`. Testes sobre PostgreSQL
  embutido: casos de uso rodando também ali, `EsquemaDoBancoTest`,
  `FidelidadeDosRepositoriosTest`, `ConcorrenciaTest`.

## Entrou nos commits `635fc4e` e `b7637ba` (antes estava só no working tree)

### orcamix-application
- novo pacote `semana/` com `AndamentoDaSemana` (+ `AndamentoDaSemanaTest`):
  em que passo da semana o restaurante está.
- ajustes pequenos em `CadastroDeItens`, `CadastroDeFornecedores`,
  `CadastroDeFuncionarios`, `CotacaoParaResponder`, `PaginaDeCotacao`, `Painel`,
  `PainelDeComparacao`, `ContagemRepository`, `CotacaoRepository`
  (e as implementações JDBC, `BancoEmMemoria` e `Cenario` nos testes).
  Detalhe exato: `git diff`.

### orcamix-web (módulo novo: Spring Boot + Thymeleaf + htmx)
- **Telas do restaurante**: entrada/login, semana, itens, fornecedores,
  funcionários, contagem, necessidade, cotação, pedidos.
- **Páginas por link**: `LinkContagemController` (`/l/{token}`) e
  `LinkCotacaoController` (`/c/{token}`); mensagens `LNK-*` para quem entra por link.
- **Segurança**: `CodificadorBcrypt`, `AutenticadorOrcaMix`, `FiltroDeLogin`,
  `LimitadorDeTentativas` (por IP e por e-mail), captcha Turnstile
  (`CaptchaTurnstile`/`CaptchaDesligado`), `FiltroDeLimiteDeLinks` (por IP/minuto),
  CSRF, cabeçalhos de segurança (CSP, Referrer-Policy, frame deny).
- **Erros**: `ErrosDaWeb`/`MensagemDeErro`/`StatusDosErros` — português, código curto,
  sem stacktrace.
- **Administração**: `ComandoDeAdministracao` para criar a conta do João e
  redefinir senha por comando.
- **Config**: `CasosDeUsoConfig` (monta tudo), `PropriedadesOrcaMix`,
  `EnderecosPublicosPorConfiguracao`.
- **Testes de web**: `SemanaCompletaWebTest` (a semana inteira pela web),
  `IsolamentoWebTest`, `LoginEHeadersWebTest`, limitador, captcha, formatos numéricos.

### Correções feitas hoje (para o build web fechar)
1. `pom.xml` raiz: `<parameters>true</parameters>` no `maven-compiler-plugin`
   (sem isso o Spring MVC não resolve `@PathVariable`/`@RequestParam`: 500).
2. **Bug real de segurança**: `FiltroDeLogin` e `FiltroDeLimiteDeLinks` testavam
   `getServletPath()`, que vem vazio em alguns contextos (MockMvc) — o filtro
   não rodava e o limite de tentativas/captcha não barrava. Agora usam a URI
   sem o context path.
3. `link-contagem.html`: o bloco de erro estava dentro do ramo "pode enviar";
   no segundo envio (link já usado, 410) o funcionário não via o código `LNK-02`.
   Bloco movido para fora do ramo.
4. `LoginEHeadersWebTest`: redirect esperado passou a ser `/entrar` (URL relativa).
