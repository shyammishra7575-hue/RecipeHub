# syntax=docker/dockerfile:1.7
# RecipeHub backend: multi-stage build -> small JRE image running as a non-root user.

# ---- Build stage -------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src

# Optional, for networks that need them (left empty they change nothing):
#   MAVEN_MIRROR_URL  - use a Maven Central mirror instead of repo.maven.apache.org
#   HTTPS_PROXY       - standard proxy build arg, copied into Maven's settings.xml
#   secret "extra_ca" - a PEM CA certificate for TLS-inspecting corporate proxies.
#                       Mounted only for the build step, never stored in an image layer.
ARG MAVEN_MIRROR_URL=""
ARG HTTPS_PROXY=""
RUN mkdir -p /root/.m2 && { \
      echo '<settings>'; \
      if [ -n "$MAVEN_MIRROR_URL" ]; then echo "<mirrors><mirror><id>mirror</id><mirrorOf>central</mirrorOf><url>${MAVEN_MIRROR_URL}</url></mirror></mirrors>"; fi; \
      if [ -n "$HTTPS_PROXY" ]; then hp="${HTTPS_PROXY#*://}"; hp="${hp%/}"; \
        echo "<proxies><proxy><id>proxy</id><active>true</active><protocol>https</protocol><host>${hp%:*}</host><port>${hp##*:}</port></proxy></proxies>"; fi; \
      echo '</settings>'; } > /root/.m2/settings.xml

COPY pom.xml .
RUN --mount=type=secret,id=extra_ca,required=false \
    --mount=type=cache,target=/root/.m2/repository \
    if [ -s /run/secrets/extra_ca ]; then \
      keytool -importcert -noprompt -cacerts -storepass changeit -alias extra-ca -file /run/secrets/extra_ca >/dev/null; fi && \
    mvn -B -q dependency:go-offline

COPY src ./src
# Tests are not run here: the integration tests need Docker (Testcontainers). Run them with
# `mvn test` on the host, see README "Running the tests".
RUN --mount=type=cache,target=/root/.m2/repository \
    mvn -B -q -DskipTests package && \
    mkdir -p /out && cp target/recipehub-backend.jar /out/app.jar

# ---- Runtime stage -----------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 recipehub && adduser -S -u 10001 -G recipehub -h /app recipehub \
    && mkdir -p /app/data/uploads && chown -R recipehub:recipehub /app
WORKDIR /app
COPY --from=build --chown=recipehub:recipehub /out/app.jar /app/app.jar
USER recipehub

ENV APP_UPLOAD_DIR=/app/data/uploads \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness >/dev/null 2>&1 || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
