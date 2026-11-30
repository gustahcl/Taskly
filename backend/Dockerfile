# Build: compila o jar com o Maven Wrapper (as dependências ficam numa camada própria, em cache).
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -q package -DskipTests && cp target/taskly-backend-*.jar app.jar

# Execução: só a JRE e o jar, rodando com um usuário sem privilégios.
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S taskly && adduser -S taskly -G taskly
COPY --from=build /app/app.jar app.jar
USER taskly
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q UP || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
