# O que está feito

Build completo verde: `mvnw clean verify` → domain 229, application 141,
persistence 172, web 85 testes, 0 falhas. Último commit: `a203854`; a trilha de
auditoria e o redesenho abaixo ainda não foram commitados.

## Trilha de auditoria e redesenho (2026-10-14, no working tree)

- **Trilha de auditoria** — quem fez o quê e quando, em todas as ações:
  - domain `auditoria/`: `Atividade`, `Autor` (usuário, funcionário ou fornecedor),
    `TipoDeAtividade`, `CategoriaDeAtividade`.
  - application: porta `AtividadeRepository`; porta `SessaoAtual` (o autor vem da
    sessão, nunca do formulário; sessão de outro restaurante derruba a ação
    inteira); `RegistroDeAtividades` grava dentro da mesma transação da ação;
    `Detalhe` escreve o texto (telefone, e-mail e observações só como
    "alterado"); `TrilhaDeAuditoria` lista, pagina e exporta — exportar também
    fica registrado. Login certo registra entrada; tentativa errada não.
  - persistence: `V2__trilha_de_auditoria.sql` — tabela `atividade` com
    `estabelecimento_id`, gatilho que recusa `UPDATE`/`DELETE` (só cresce),
    checagens de formato; `AtividadeRepositoryJdbc`.
  - web: `SessaoDoSpring`; tela **Histórico** (`/historico`, filtro por área,
    paginação) e planilha `/historico.csv` (BOM, `;`, proteção contra fórmula no
    Excel em `Csv`); "Atividade recente" na Semana.
- **Redesenho do front**: menu lateral fixo no PC e recolhível no celular
  (`interface.js`, sem script inline), branco e azul por padrão e tema escuro no botão do menu
  (`tema.js` aplica a escolha guardada antes de pintar a página), ícones SVG
  (`icones.html`), cabeçalhos, indicadores, avisos com ícone, confirmação antes de
  ação irreversível (`data-confirmar`), tabelas que viram cartões no celular
  (`table.empilhar`). Páginas por link e login/erro nunca levam o menu do
  restaurante, mesmo com alguém logado no navegador (`menu == ''` no `layout`).
- **Testado no navegador de verdade** (`DesenvolvimentoLocal`): a semana inteira no
  celular (390 px) e o layout no PC (1366 px), modo claro e escuro; nenhuma tela com
  script/estilo inline (CSP).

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
