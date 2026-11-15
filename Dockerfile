FROM --platform=$BUILDPLATFORM node:20-alpine AS web-build
WORKDIR /workspace/rediboard-web
COPY rediboard-web/package.json rediboard-web/package-lock.json ./
RUN npm ci
COPY rediboard-web/ ./
RUN npm run build

FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-17 AS server-build
WORKDIR /workspace
COPY pom.xml ./
COPY rediboard-server/pom.xml rediboard-server/pom.xml
RUN mvn -B -pl rediboard-server dependency:go-offline
COPY rediboard-server/src rediboard-server/src
COPY --from=web-build /workspace/rediboard-web/dist/ rediboard-web/dist/
RUN mvn -B -pl rediboard-server package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN mkdir -p /app/data && chown -R 65532:65532 /app
COPY --from=server-build --chown=65532:65532 /workspace/rediboard-server/target/rediboard-server-*.jar /app/app.jar
USER 65532:65532
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
