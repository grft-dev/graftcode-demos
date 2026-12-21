# syntax=docker/dockerfile:1

# ---------------------------------------------------------------------------
# Stage 1 - build and test the Java module
# ---------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /usr/app
COPY pom.xml ./
COPY src ./src
# The JUnit suite runs during the image build: a BUILD SUCCESS means tests passed.
RUN mvn -B clean package

# ---------------------------------------------------------------------------
# Stage 2 - Graftcode Gateway runtime hosting the thin JAR
# ---------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21
WORKDIR /usr/app
COPY --from=build /usr/app/target/expense-policy-engine-1.0.0.jar /usr/app/expense-policy-engine-1.0.0.jar
# Install the Graftcode Gateway (gg) from the official release channel.
RUN curl -fsSL grft.dev/get/gg | sh && dpkg -i gg.deb && rm gg.deb

# --port (80)    : Gateway RPC + MCP (http://<host>:80/mcp) + Graftcode Vision WebSocket.
# --httpPort (81): second HTTP stack serving Graftcode Vision UI and /status.
EXPOSE 80 81

HEALTHCHECK --interval=30s --timeout=3s --retries=5 \
  CMD curl -f http://localhost:80/status || exit 1

# GC_PROJECT_KEY is injected at runtime (docker-compose / .env) and never baked into the
# image. When present it is passed as --projectKey, so the Gateway registers in the portal
# project and its MCP endpoint becomes project-backed.
CMD ["sh", "-c", "if [ -n \"$GC_PROJECT_KEY\" ]; then exec gg --modules /usr/app/expense-policy-engine-1.0.0.jar --projectKey \"$GC_PROJECT_KEY\"; else exec gg --modules /usr/app/expense-policy-engine-1.0.0.jar; fi"]
