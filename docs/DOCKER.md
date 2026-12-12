# Docker Deployment & Configuration Guide

RediBoard ships as a single, self-contained multi-architecture container image (`linux/amd64` and `linux/arm64`) bundling the Spring Boot WebFlux backend, React frontend, and embedded H2 persistence for Saved Views on port `8080`.

- **Registry:** `ghcr.io/mcakar-dev/rediboard`
- **Supported Architectures:** `linux/amd64` (Windows/Linux/Intel macOS), `linux/arm64` (Apple Silicon/ARM Linux)
- **Container Runtime:** Eclipse Temurin Java 17 JRE running as non-root user `65532:65532`
- **Default Port:** `8080` (`SERVER_PORT`)
- **Persistent Data Directory:** `/app/data` (embedded H2 database for Saved Views)

---

## Table of Contents

- [Quick Start](#quick-start)
  - [1. `docker run` (No Repository Clone Required)](#1-docker-run-no-repository-clone-required)
  - [2. Docker Compose (RediBoard + Local Redis Bundle)](#2-docker-compose-rediboard--local-redis-bundle)
  - [3. Docker Compose Standalone (Connect to Host / External / Remote Redis)](#3-docker-compose-standalone-connect-to-host--external--remote-redis)
- [Connecting to Redis Topologies](#connecting-to-redis-topologies)
  - [Redis Running on the Host Machine](#redis-running-on-the-host-machine)
  - [Redis in Another Docker Compose Stack](#redis-in-another-docker-compose-stack)
  - [Remote / Cloud / TLS / ACL Redis](#remote--cloud--tls--acl-redis)
  - [Configuring Multiple Redis Instances](#configuring-multiple-redis-instances)
- [Persistent Storage & Non-Root Permissions (`/app/data`)](#persistent-storage--non-root-permissions-appdata)
- [Complete Environment Variable Reference](#complete-environment-variable-reference)
  - [Server & JVM Options](#server--jvm-options)
  - [Redis Instances (`REDIS_INSTANCES_<n>_*`)](#redis-instances-redis_instances_n_)
  - [CLI Console & Command Safety](#cli-console--command-safety)
  - [Dashboard Monitoring, CORS & OpenAPI](#dashboard-monitoring-cors--openapi)
- [Custom `application.yml` Override](#custom-applicationyml-override)
- [Production Hardening & Reverse Proxy](#production-hardening--reverse-proxy)
- [Building from Source Locally](#building-from-source-locally)
- [Troubleshooting](#troubleshooting)

---

## Quick Start

### 1. `docker run` (No Repository Clone Required)

Connect RediBoard to a Redis server running on your host machine:

```bash
docker run -d \
  --name rediboard \
  -p 127.0.0.1:8080:8080 \
  --add-host=host.docker.internal:host-gateway \
  -v rediboard-data:/app/data \
  -e REDIS_INSTANCES_0_NAME="Local Redis" \
  -e REDIS_INSTANCES_0_HOST="host.docker.internal" \
  -e REDIS_INSTANCES_0_PORT=6379 \
  ghcr.io/mcakar-dev/rediboard:latest
```

Open [http://localhost:8080](http://localhost:8080) in your browser.

> Pin a release version instead of `latest` in stable environments (for example `ghcr.io/mcakar-dev/rediboard:0.2.0` or `:0.2`). The image includes a built-in `HEALTHCHECK` probing `GET /api/config`.

---

### 2. Docker Compose (RediBoard + Local Redis Bundle)

Starts RediBoard and a local `redis:7-alpine` container together using [docker/docker-compose.yml](../docker/docker-compose.yml):

```bash
docker compose -f docker/docker-compose.yml up -d
```

To build locally from source instead of pulling GHCR:

```bash
docker compose -f docker/docker-compose.yml up -d --build
```

To disable the interactive CLI console across both backend API (`403 CLI_DISABLED`) and UI navigation:

```bash
CLI_ENABLED=false docker compose -f docker/docker-compose.yml up -d
```

---

### 3. Docker Compose Standalone (Connect to Host / External / Remote Redis)

Uses [docker/docker-compose.standalone.yml](../docker/docker-compose.standalone.yml) (bound to loopback `127.0.0.1:${SERVER_PORT:-8080}:8080`) and [docker/.env.standalone.example](../docker/.env.standalone.example) to connect a single RediBoard container to a local Compose Redis (`host.docker.internal`) and optionally a remote Redis server (uncomment the `REDIS_INSTANCES_1_*` block in `docker-compose.standalone.yml` if needed):

```bash
cp docker/.env.standalone.example docker/.env
# Edit docker/.env with your hosts, credentials, SSL, and READONLY flags
docker compose --env-file docker/.env -f docker/docker-compose.standalone.yml up -d
```

Or inline without creating a `.env` file (first uncomment the optional `REDIS_INSTANCES_1_*` block in `docker/docker-compose.standalone.yml` if configuring the second remote instance):

```bash
LOCAL_REDIS_HOST="host.docker.internal" \
LOCAL_REDIS_PORT=6379 \
REMOTE_REDIS_NAME="Production Read-Only" \
REMOTE_REDIS_HOST="redis.internal.example.com" \
REMOTE_REDIS_PASSWORD="your-password" \
REMOTE_REDIS_SSL=true \
REMOTE_REDIS_READONLY=true \
CLI_ENABLED=false \
docker compose -f docker/docker-compose.standalone.yml up -d
```

---

## Connecting to Redis Topologies

### Redis Running on the Host Machine

Inside a Docker container, `localhost` refers to the RediBoard container itself, **not** your host machine.

- Use `REDIS_INSTANCES_0_HOST=host.docker.internal`.
- Include `--add-host=host.docker.internal:host-gateway` (or `extra_hosts: ["host.docker.internal:host-gateway"]` in Compose) so Linux Docker engines resolve `host.docker.internal` reliably.
- Ensure Redis on the host is listening on an interface reachable from the Docker bridge (or mapped via `-p 6379:6379` by another container).

### Redis in Another Docker Compose Stack

Attach RediBoard to the existing Compose network and target the Redis **service or container name**:

```yaml
services:
  rediboard:
    image: ghcr.io/mcakar-dev/rediboard:latest
    ports:
      - "127.0.0.1:8080:8080"
    environment:
      - REDIS_INSTANCES_0_NAME=App Redis
      - REDIS_INSTANCES_0_HOST=app-redis
      - REDIS_INSTANCES_0_PORT=6379
    volumes:
      - rediboard-data:/app/data
    networks:
      - existing-app-network

networks:
  existing-app-network:
    external: true

volumes:
  rediboard-data:
```

### Remote / Cloud / TLS / ACL Redis

```bash
docker run -d \
  --name rediboard \
  -p 127.0.0.1:8080:8080 \
  -v rediboard-data:/app/data \
  -e REDIS_INSTANCES_0_NAME="Managed Production Redis" \
  -e REDIS_INSTANCES_0_HOST="prod-redis.example.com" \
  -e REDIS_INSTANCES_0_PORT=6380 \
  -e REDIS_INSTANCES_0_USERNAME="readonly-ops" \
  -e REDIS_INSTANCES_0_PASSWORD="strong-secret-password" \
  -e REDIS_INSTANCES_0_SSL=true \
  -e REDIS_INSTANCES_0_READONLY=true \
  -e CLI_ENABLED=false \
  ghcr.io/mcakar-dev/rediboard:latest
```

### Configuring Multiple Redis Instances

Instances are bound as a Spring map (`redis.instances` keyed by index string `0`, `1`, `2`, ... — see [ADR-011](adr/011-map-based-instance-config-binding.md)):

- Index `0` inherits YAML defaults (`Local Redis`, `localhost`, `6379`, `database: 0`, `ssl: false`, `readOnly: false`), so you only need to override the fields you want to change.
- **Additional instances (`1`, `2`, ...) have no YAML defaults**, so every required property (`_NAME`, `_HOST`, `_PORT`) must be set explicitly (`_DATABASE`, `_SSL`, and `_READONLY` default to `0`, `false`, and `false` if omitted).
- Each configured instance must have a **unique `host` + `port` + `database` combination** (startup validation rejects duplicate connection targets).

Example with two instances:

```yaml
environment:
  - REDIS_INSTANCES_0_NAME=Local Staging
  - REDIS_INSTANCES_0_HOST=host.docker.internal
  - REDIS_INSTANCES_0_PORT=6379

  - REDIS_INSTANCES_1_NAME=Production Replica
  - REDIS_INSTANCES_1_HOST=redis-ro.example.com
  - REDIS_INSTANCES_1_PORT=6379
  - REDIS_INSTANCES_1_PASSWORD=${PROD_REDIS_PASSWORD}
  - REDIS_INSTANCES_1_DATABASE=0
  - REDIS_INSTANCES_1_SSL=true
  - REDIS_INSTANCES_1_READONLY=true
```

---

## Persistent Storage & Non-Root Permissions (`/app/data`)

RediBoard stores **Saved Views** in an embedded H2 database (`r2dbc:h2:file:///./data/rediboard;DB_CLOSE_ON_EXIT=FALSE`) relative to `/app`, which maps to `/app/data` inside the container.

Because the image runs as non-root user **`65532:65532`**:

- **Recommended — Named Docker Volume:**
  ```yaml
  volumes:
    - rediboard-data:/app/data
  ```
  Docker initializes the volume with permissions owned by `65532:65532` automatically.

- **Host Bind Mount:**
  If you bind-mount a host directory (`-v ./rediboard-data:/app/data`), create and `chown` it for UID/GID `65532` before starting the container:
  ```bash
  mkdir -p ./rediboard-data
  sudo chown -R 65532:65532 ./rediboard-data
  ```

Without mounting `/app/data`, Saved Views remain intact across container restarts (`docker restart`) but are lost when the container is removed (`docker rm` / `docker compose down`). Up to `200` Saved Views are allowed per instance store. If `/app/data` is unwritable, RediBoard still boots and serves Redis browsing (`GET /api/views` degrades gracefully to `[]`), while Saved View writes/deletes fail.

---

## Complete Environment Variable Reference

### Server & JVM Options

| Variable | Default | Description |
|----------|---------|-------------|
| `SERVER_PORT` | `8080` | HTTP + WebSocket listen port inside the container |
| `JAVA_TOOL_OPTIONS` | *(JRE default)* | JVM tuning flags (for example `-Xms256m -Xmx512m` or custom truststore `-Djavax.net.ssl.trustStore=...`) |
| `SPRING_CONFIG_ADDITIONAL_LOCATION` | *(unset)* | Path to an extra mounted YAML/properties file (for example `optional:file:/app/config/application.yml`) |

### Redis Instances (`REDIS_INSTANCES_<n>_*`)

Replace `<n>` with `0`, `1`, `2`, etc. Only index `0` has fallback defaults from `application.yml`.

| Variable | Index `0` Default | Validation / Notes | Description |
|----------|-------------------|--------------------|-------------|
| `REDIS_INSTANCES_<n>_NAME` | `Local Redis` | Required (`@NotBlank`) | Display name in Instances table and header switcher |
| `REDIS_INSTANCES_<n>_HOST` | `localhost` | Required (`@NotBlank`) | Redis hostname, Docker service name, or IP |
| `REDIS_INSTANCES_<n>_PORT` | `6379` | `1`–`65535` | Redis TCP port |
| `REDIS_INSTANCES_<n>_USERNAME` | *(empty)* | Optional | Redis 6+ ACL username |
| `REDIS_INSTANCES_<n>_PASSWORD` | *(empty)* | Optional (masked in logs) | Redis `AUTH` / ACL password |
| `REDIS_INSTANCES_<n>_DATABASE` | `0` | `0`–`15` | Default logical database index on startup |
| `REDIS_INSTANCES_<n>_SSL` | `false` | `true` / `false` | Enable TLS/SSL for this Lettuce client |
| `REDIS_INSTANCES_<n>_READONLY` | `false` | `true` / `false` | Blocks all write/mutation operations (`SET`, `HSET`, `DEL`, `FLUSHDB`, etc.) with `403 BLOCKED_COMMAND` across both UI editors and CLI |

### CLI Console & Command Safety

| Variable | Default | Description |
|----------|---------|-------------|
| `CLI_ENABLED` | `true` | Global CLI kill-switch. Setting `false` rejects `POST .../cli` with `403 CLI_DISABLED`, reports `{"cliEnabled":false,"version":"0.2.0"}` from `/api/config`, hides CLI nav/Command Palette entries, and locks `/cli`. |
| `CLI_ALLOWLIST_ENABLED` | `false` | When `true`, CLI execution strictly rejects every command outside the allowlist (`rediboard.cli.allowed-commands`). |
| `REDIBOARD_CLI_ALLOWED_COMMANDS` | *(48 built-in read-only commands)* | Comma-separated uppercase override when `CLI_ALLOWLIST_ENABLED=true` (for example `PING,DBSIZE,INFO,SCAN,TYPE,TTL,GET`). Omit to keep the built-in read-only allowlist in [CliSafetyProperties.java](../rediboard-server/src/main/java/io/github/mcakardev/rediboard/config/CliSafetyProperties.java#L28-L35). |
| `CLI_MAX_CONCURRENT` | `2` | Maximum concurrent CLI commands executing per Redis instance (exceeding returns `429 RATE_LIMITED`). |
| `CLI_MAX_REQUESTS_PER_WINDOW` | `30` | Maximum CLI requests allowed per instance within `CLI_RATE_WINDOW`. |
| `CLI_RATE_WINDOW` | `10s` | Sliding rate-limit window (`Duration` syntax such as `10s`, `1m`). |

### Dashboard Monitoring, CORS & OpenAPI

| Variable | Default | Description |
|----------|---------|-------------|
| `MONITORING_METRICS_INTERVAL` | `5s` | Push interval for live Dashboard WebSocket snapshots (`/ws/instances/{instanceId}/metrics`). |
| `MONITORING_MAX_WS_SESSIONS` | `100` | Maximum concurrent WebSocket monitoring sessions (`1013` close status on overflow). |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | Comma-separated allowed origins for cross-origin `/api/**` REST calls and `/ws/**` WebSocket handshakes. Not required for same-origin access on port `8080`. |
| `SPRINGDOC_API_DOCS_ENABLED` | `false` | Enable `/api-docs` OpenAPI JSON endpoint (disabled by default; opt-in for dev). |
| `SPRINGDOC_SWAGGER_UI_ENABLED` | `false` | Enable `/swagger-ui.html` interactive Swagger UI (disabled by default; opt-in for dev). |

---

## Custom `application.yml` Override

For large multi-instance setups or strict allowlists, mount a custom YAML file into the container cleanly without touching the image:

```bash
docker run -d \
  --name rediboard \
  -p 127.0.0.1:8080:8080 \
  -v rediboard-data:/app/data \
  -v ./rediboard-prod.yml:/app/config/application.yml:ro \
  -e SPRING_CONFIG_ADDITIONAL_LOCATION="optional:file:/app/config/application.yml" \
  ghcr.io/mcakar-dev/rediboard:latest
```

---

## Production Hardening & Reverse Proxy

RediBoard **does not include built-in authentication in `v0.2.x`**. Built-in security defaults include loopback bindings in Compose, default-disabled Swagger/OpenAPI endpoints, and HTTP security headers (`Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`) via `SecurityHeadersWebFilter`. When deploying outside `localhost`:

1. **Bind only to loopback or a private network:** `-p 127.0.0.1:8080:8080`.
2. **Disable or lock down mutating capabilities for sensitive environments** (Swagger/API docs are already `false` by default):
   ```yaml
   environment:
     - CLI_ENABLED=false
     - REDIS_INSTANCES_0_READONLY=true
   ```
3. **Terminate TLS and enforce authentication at a reverse proxy** (Nginx, Caddy, Traefik, Cloud Load Balancer, VPN/SSO gateway).
4. **Forward WebSocket upgrade headers** for `/ws/**` so the Live Dashboard streams properly behind your proxy:
   ```nginx
   location / {
       proxy_pass http://127.0.0.1:8080;
       proxy_http_version 1.1;
       proxy_set_header Host $host;
       proxy_set_header X-Forwarded-Proto $scheme;
       proxy_set_header Upgrade $http_upgrade;
       proxy_set_header Connection "upgrade";
   }
   ```
   *(If your proxy serves RediBoard from a different origin than the API/WebSocket endpoint, add that origin to `CORS_ALLOWED_ORIGINS`.)*

---

## Building from Source Locally

```bash
# Single-architecture local build (loads into local Docker daemon)
docker build -t rediboard:local .

# Multi-architecture build verification (linux/amd64 and linux/arm64)
docker buildx build --platform linux/amd64,linux/arm64 .
```

The [Dockerfile](../Dockerfile) uses `FROM --platform=$BUILDPLATFORM` with BuildKit cache mounts for Node `20.19-alpine` (`rediboard-web`) and Maven `3.9.9-eclipse-temurin-17` (`rediboard-server`) compilation stages and copies the platform-independent JAR into `eclipse-temurin:17-jre-noble` for both `amd64` and `arm64`.

---

## Troubleshooting

| Symptom | Cause | Fix |
|---------|-------|-----|
| Instance status stays disconnected with `localhost:6379` inside Docker | `localhost` inside the container points to the RediBoard container itself | Set `REDIS_INSTANCES_0_HOST=host.docker.internal` (with `--add-host=host.docker.internal:host-gateway`) or target the Redis container/service name on a shared Docker network |
| Saved Views fail to persist or `/api/views` returns empty after writes | Bind-mounted host directory `/app/data` isn't writable by UID/GID `65532` (RediBoard still boots and degrades `GET /api/views` gracefully) | Prefer a named volume (`rediboard-data:/app/data`) or run `chown -R 65532:65532 <host-dir>` |
| Startup error about duplicate instance targets | Two configured `REDIS_INSTANCES_<n>_*` entries share the same `host`, `port`, and `database` | Give each instance a distinct `host`, `port`, or `database` index |
| Dashboard shows disconnected / fallback polling behind Nginx or Caddy | Reverse proxy strips `Upgrade` / `Connection` headers on `/ws/**` | Enable WebSocket header forwarding (`Upgrade` and `Connection "upgrade"`) |
| `403 CLI_DISABLED` or missing CLI Console link | `CLI_ENABLED` is set to `false` | Set `CLI_ENABLED=true` if CLI access is intended |
