# syntax=docker/dockerfile:1

# ---- Build: compiles with the Maven Wrapper on a JDK 21 ----
FROM eclipse-temurin:21.0.13.1_2-jdk-alpine-3.24 AS build
WORKDIR /workspace

# Dependencies first: this layer is rebuilt only when the POM or the wrapper change.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

# Tests run in CI (./mvnw verify, with Testcontainers); the image build only packages.
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/ecommerce-backend-*.jar extract --layers --launcher --destination extracted

# ---- Runtime: JRE only, non-root ----
FROM eclipse-temurin:21.0.13.1_2-jre-alpine-3.24
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app -H -h /app app
WORKDIR /app

# Spring Boot layers, from the least to the most frequently changed, so a code change
# only replaces the last layer.
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER app
EXPOSE 8080

# The heap follows the container memory limit; an OutOfMemoryError stops the process so
# the orchestrator restarts it instead of leaving it half-working.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    SPRING_PROFILES_ACTIVE=prod

HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=5 \
    CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
