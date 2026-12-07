# Etapa 1: compila o jar com Maven (não precisa de Java nem Maven instalados na máquina)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true
COPY src ./src
RUN mvn -B -q -DskipTests package

# Etapa 2: imagem final só com o JRE e o jar, rodando com usuário sem privilégios
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
ENV TZ=America/Sao_Paulo
RUN addgroup -S servicehub && adduser -S servicehub -G servicehub
COPY --from=build /app/target/*.jar app.jar
USER servicehub
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
    CMD wget -qO- http://localhost:8080/api/v1/info > /dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
