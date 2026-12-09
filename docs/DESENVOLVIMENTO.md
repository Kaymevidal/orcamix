# Guia de desenvolvimento

## Pré-requisitos

- **JDK 21** (Temurin ou equivalente), com `JAVA_HOME` apontando para ele
- Maven **não** precisa estar instalado: use o wrapper (`mvnw` / `mvnw.cmd`)
- PostgreSQL **não** precisa estar instalado: os testes e o modo de desenvolvimento sobem
  um PostgreSQL embutido, distribuído como dependência Maven

## Abrir o projeto na IDE

- Abra a pasta **raiz** do repositório como projeto **Maven** (importe o `pom.xml` da raiz,
  não o de um módulo). Os módulos são `orcamix-domain`, `orcamix-application`,
  `orcamix-persistence` e `orcamix-web`.
- Project SDK / Java language level: **21**.
- Encoding: **UTF-8**.
- **IntelliJ IDEA**: *Settings → Build Tools → Maven → Runner → JRE* = JDK 21. A flag
  `-parameters` já vem do `pom.xml`; basta recarregar o projeto Maven.
- **VS Code**: extensão *Extension Pack for Java*, com `java.configuration.runtimes`
  apontando para o JDK 21.

## Comandos

```bash
./mvnw clean verify                          # build completo com testes (~3 min)
./mvnw -pl orcamix-domain test               # só as regras de negócio
./mvnw -pl orcamix-web -am verify            # web e o que ele precisa
./mvnw -pl orcamix-persistence -am verify    # persistência + casos de uso no PostgreSQL
```

No Windows, use `.\mvnw.cmd` no lugar de `./mvnw`.

Rodar um teste só:

```bash
./mvnw test -Dtest=NomeDaClasse#nomeDoMetodo -Dsurefire.failIfNoSpecifiedTests=false
```

Relatórios ficam em `<modulo>/target/surefire-reports/`.

## Rodar a aplicação em desenvolvimento

Sem PostgreSQL instalado: a classe `DesenvolvimentoLocal`
(`orcamix-web/src/test/java/br/com/kvmsystem/orcamix/web/DesenvolvimentoLocal.java`) sobe
um PostgreSQL embutido na porta 54329, aplica as migrations, desliga o captcha, libera o
cookie sem HTTPS e cria a conta de desenvolvimento.

- Endereço: <http://localhost:8080>
- Credenciais de desenvolvimento: declaradas como constantes na própria classe
- Dados em `.dev-data/`, fora do git — apague a pasta para recomeçar

Na IDE, execute o `main` de `DesenvolvimentoLocal` (classpath de teste do módulo
`orcamix-web`).

Pelo terminal, a partir da raiz: compile com `./mvnw -pl orcamix-web -am test-compile`,
monte o classpath com `dependency:build-classpath -Dmdep.includeScope=test` e rode
`java -cp <classpath> br.com.kvmsystem.orcamix.web.DesenvolvimentoLocal`.

Em produção a aplicação sobe por `OrcaMixApplication`, com as variáveis
`SPRING_DATASOURCE_*` e as do `application.properties`.

## Armadilhas já mapeadas

- **`-parameters`** — sem `<parameters>true</parameters>` no `maven-compiler-plugin`, o
  Spring MVC devolve 500 (`Name for argument ... not specified`). Já está no `pom.xml`
  raiz; se a IDE compilar por conta própria em vez de delegar ao Maven, ative a delegação
  ou a flag na IDE.
- **`getServletPath()` vazio** — não use para decidir rota em filtros; use
  `getRequestURI()` sem o context path.
- **Redirects do Spring Security** — URL relativa (`/entrar`), não absoluta.
- **Fins de linha** — em Windows o git avisa que LF vira CRLF nos arquivos modificados.
  É inofensivo, mas evite reformatar arquivos inteiros sem necessidade.
- **Caminho com acento** — funciona, mas se alguma ferramenta engasgar, clone para uma
  pasta sem acento.
- **Aviso do Mockito sobre self-attaching** nos testes web é aviso, não erro.

## Antes de commitar

`./mvnw clean verify` tem que passar. As regras de arquitetura são verificadas pelo
`maven-enforcer-plugin` durante o build — veja [ARQUITETURA.md](ARQUITETURA.md).
