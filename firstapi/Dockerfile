# ---- Stage 1: Build & extract layered JAR with JDK 25 ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# Copy Maven wrapper & pom.xml first to cache dependency downloads
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline

# Copy source and package the fat JAR
COPY src src
RUN ./mvnw -q package -DskipTests \
    && cp target/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# ---- Stage 2: Slim JRE 25 runtime image ----
FROM eclipse-temurin:25-jre
WORKDIR /app

# Run as a non-root user with a numeric UID
RUN groupadd -r -g 1001 app && useradd -r -u 1001 -g app app

# Copy Spring Boot layers from least-changed to most-changed
COPY --from=build --chown=app:app /app/extracted/dependencies/ ./
COPY --from=build --chown=app:app /app/extracted/spring-boot-loader/ ./
COPY --from=build --chown=app:app /app/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=app:app /app/extracted/application/ ./

USER 1001:1001
EXPOSE 8080

# Exec form so the JVM receives SIGTERM cleanly; cap heap for 512 MB free-tier RAM
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70.0", "org.springframework.boot.loader.launch.JarLauncher"]