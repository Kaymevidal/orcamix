# Ambiente, IDE e armadilhas

## Pré-requisitos

- **JDK 21** (Temurin). Nesta máquina há só JREs no sistema; o JDK 21 está em
  `C:\Users\Kayo\.jdks\jdk-21.0.12.1+1` (não está no PATH, `JAVA_HOME` não é global).
- Maven **não** precisa estar instalado: use o wrapper (`mvnw` / `mvnw.cmd`, Maven 3.9.9).
- Não precisa instalar PostgreSQL: os testes sobem um PostgreSQL embutido.

## Configurar a IDE (qualquer uma)

- Abrir a pasta raiz como projeto **Maven** (`pom.xml` raiz; módulos: `orcamix-domain`,
  `orcamix-application`, `orcamix-persistence`, `orcamix-web`).
- Project SDK / Java language level: **21**.
- IntelliJ: *Settings → Build → Compiler → Java Compiler → Additional parameters*
  não é necessário (o `-parameters` vem do Maven); basta recarregar o projeto Maven.
  *Settings → Build Tools → Maven → Runner → JRE* = JDK 21.
- VS Code: extensão *Extension Pack for Java*; apontar `java.configuration.runtimes`
  para o JDK 21.
- Encoding: **UTF-8**. O caminho da pasta tem `ç` (`OrçaMix`, nome antigo do projeto); funciona, mas se a IDE
  ou alguma ferramenta engasgar com o caminho, clone/mova para uma pasta sem acento.

## Comandos

PowerShell:

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\jdk-21.0.12.1+1"
.\mvnw.cmd -B clean verify                       # tudo (~3 min)
.\mvnw.cmd -B -pl orcamix-domain test            # só as regras de negócio
.\mvnw.cmd -B -pl orcamix-web -am verify         # web e o que ele precisa
.\mvnw.cmd -B -pl orcamix-persistence -am verify # persistência + casos de uso no PostgreSQL
```

Bash:

```bash
JAVA_HOME="C:/Users/Kayo/.jdks/jdk-21.0.12.1+1" ./mvnw -B clean verify
```

Um teste só: `-Dtest=Classe#metodo -Dsurefire.failIfNoSpecifiedTests=false`.
Relatórios: `<modulo>/target/surefire-reports/`.

## Rodar a aplicação em desenvolvimento

Sem PostgreSQL instalado: a classe de teste `DesenvolvimentoLocal`
(`orcamix-web/src/test/java/.../web/`) sobe um PostgreSQL embutido na porta 54329
com dados em `.dev-data/` (fora do git; apague a pasta para recomeçar), captcha
desligado, cookie sem HTTPS e cria a conta de dev.

- Endereço: http://localhost:8080
- Conta de dev: `dev@orcamix.local` / `senha-de-dev-123`
- Na IDE: executar o `main` de `DesenvolvimentoLocal` (classpath de teste do módulo `orcamix-web`).
- Pelo terminal, a partir da raiz: compilar com
  `mvnw -pl orcamix-web -am test-compile`, montar o classpath com
  `dependency:build-classpath -Dmdep.includeScope=test` e rodar
  `java -cp <test-classes;classes;...> br.com.kvmsystem.orcamix.web.DesenvolvimentoLocal`.

Produção usa `OrcaMixApplication` com `SPRING_DATASOURCE_*` e as variáveis do
`application.properties`. A conta do João sai do `ComandoDeAdministracao`.

## Armadilhas já encontradas

- **`-parameters`**: sem `<parameters>true</parameters>` no `maven-compiler-plugin`,
  o Spring MVC dá 500 (`Name for argument ... not specified`). Já está no `pom.xml`
  raiz; se a IDE compilar por conta própria (build "pela IDE", não pelo Maven),
  ative a delegação do build para o Maven ou a flag `-parameters` na IDE.
- **`getServletPath()` vazio**: não use para decidir rota em filtros; use
  `getRequestURI()` sem o context path.
- **Redirects do Spring Security**: URL relativa (`/entrar`), não absoluta.
- **Fins de linha**: o git avisa que LF vira CRLF nos arquivos modificados;
  inofensivo, mas evite reformatar arquivos inteiros sem necessidade.
- **Console do Windows** mostra `Or?aMix`/`Jo?o`: só exibição, o build funciona.
- **Mockito self-attaching**: aviso nos testes web, não é erro.
