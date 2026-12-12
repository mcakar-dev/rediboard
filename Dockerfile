# syntax=docker/dockerfile:1

FROM --platform=$BUILDPLATFORM node:20.19-alpine AS web-build
WORKDIR /workspace/rediboard-web
COPY rediboard-web/package.json rediboard-web/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY rediboard-web/ ./
RUN npm run build

FROM --platform=$BUILDPLATFORM maven:3.9.9-eclipse-temurin-17 AS server-build
WORKDIR /workspace
COPY pom.xml ./
COPY rediboard-server/pom.xml rediboard-server/pom.xml
RUN --mount=type=cache,target=/root/.m2 mvn -B -pl rediboard-server dependency:go-offline
COPY rediboard-server/src rediboard-server/src
COPY --from=web-build /workspace/rediboard-web/dist/ rediboard-web/dist/
RUN --mount=type=cache,target=/root/.m2 mvn -B -pl rediboard-server package -DskipTests \
  && set -- rediboard-server/target/rediboard-server-*.jar \
  && test "$#" -eq 1 \
  && cp "$1" /workspace/app.jar

FROM eclipse-temurin:17-jre-noble
WORKDIR /app
RUN mkdir -p /app/data && chown -R 65532:65532 /app
COPY --from=server-build --chown=65532:65532 /workspace/app.jar /app/app.jar
USER 65532:65532
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD curl -fsS "http://127.0.0.1:${SERVER_PORT:-8080}/api/config" >/dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
