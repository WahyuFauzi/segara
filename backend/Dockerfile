# syntax=docker/dockerfile:1

# ---------- build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Copy the reactor POMs first so dependency resolution is cached independently
# of source changes.
COPY pom.xml ./
COPY segara-domain/pom.xml segara-domain/
COPY segara-core/pom.xml segara-core/
COPY segara-app/pom.xml segara-app/

# Copy sources and build the executable Spring Boot jar.
# Tests run in CI (.github/workflows/ci.yml), not inside the image.
COPY segara-domain/src segara-domain/src
COPY segara-core/src segara-core/src
COPY segara-app/src segara-app/src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -pl segara-app -am -DskipTests package

# ---------- runtime ----------
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN apk add --no-cache wget \
 && addgroup -S app \
 && adduser -S -G app app

WORKDIR /app
COPY --from=build /build/segara-app/target/segara-app-0.1.0-SNAPSHOT.jar /app/segara.jar
RUN chown -R app:app /app

# Spring Boot binds server.port from SERVER_PORT (relaxed binding), so the
# container port is configurable without a rebuild.
ENV SERVER_PORT=8080 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport"

USER app
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=45s --retries=3 \
  CMD wget -qO- "http://127.0.0.1:${SERVER_PORT}/actuator/health" >/dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/segara.jar"]
