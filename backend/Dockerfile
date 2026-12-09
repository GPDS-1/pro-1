# ---- build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Las pruebas usan H2 en memoria: corren aquí mismo, sin MySQL.
ARG SKIP_TESTS=false
RUN mvn -B -q package -DskipTests=${SKIP_TESTS}

# ---- runtime ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /app/target/cafeteria-api.jar app.jar
USER app
EXPOSE 8080
# El límite de memoria (-Xmx256m) llega por JAVA_TOOL_OPTIONS desde docker-compose.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
