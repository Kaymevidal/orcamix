# OrçaMix — imagem para qualquer hospedagem que rode container (hoje, a VM da Oracle).
# Configuração só por variável de ambiente: ver orcamix-web/src/main/resources/application.properties.
# Os testes rodam fora daqui (mvnw clean verify antes do commit): a imagem só empacota.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /fonte
COPY . .
# checkout no Windows pode trazer o script do wrapper com CRLF
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q -DskipTests -pl orcamix-web -am package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home orcamix
WORKDIR /app
COPY --from=build /fonte/orcamix-web/target/orcamix-web-*-SNAPSHOT.jar app.jar
USER orcamix
# plano gratuito costuma ter 512 MB: o heap acompanha o limite do container
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
