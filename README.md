<p align="center">
  <img src="docs/assets/logo.svg" alt="RediBoard Logo" width="64" height="64" />
</p>

<h1 align="center">RediBoard</h1>

<p align="center">Modern, open-source web UI for Redis management and monitoring.</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License: MIT" /></a>
  <a href="https://openjdk.org/projects/jdk/17/"><img src="https://img.shields.io/badge/Java-17-orange.svg" alt="Java" /></a>
  <a href="https://spring.io/projects/spring-boot"><img src="https://img.shields.io/badge/Spring%20Boot-3.x-green.svg" alt="Spring Boot" /></a>
  <a href="https://react.dev/"><img src="https://img.shields.io/badge/React-19-61DAFB.svg" alt="React" /></a>
  <a href="https://www.typescriptlang.org/"><img src="https://img.shields.io/badge/TypeScript-6.0-3178C6.svg" alt="TypeScript" /></a>
</p>

---

## What is RediBoard?

RediBoard is a free, open-source web-based UI for managing and monitoring Redis instances. It delivers a modern, production-ready management experience through a lightweight web interface that any team member can access from a browser.

### Why RediBoard?

Most Redis management tools suffer from fundamental problems:

- **Electron bloat** — Heavy desktop apps that consume excessive RAM and freeze on large datasets
- **Raw data blindness** — Tools that show raw bytes instead of understanding data semantics
- **Production safety gaps** — No protection against destructive commands like `FLUSHALL` or blocking `KEYS *`
- **Limited web access** — Desktop-only tools make team collaboration difficult

RediBoard takes a different approach — a **lightweight web-based UI** with **SCAN-first safety**, **smart filtering**, and **real-time monitoring**.

---

## Screenshots

### Key Browser (Dark Mode)
![RediBoard Key Browser](docs/assets/screenshots/key-browser-dark.png)

### Real-Time Dashboard (Dark Mode)
![RediBoard Dashboard](docs/assets/screenshots/dashboard-dark.png)

### Multi-Instance Management (Dark Mode)
![RediBoard Instances](docs/assets/screenshots/instances-dark.png)

### Interactive CLI Console (Dark Mode)
![RediBoard CLI Console](docs/assets/screenshots/cli-console-dark.png)

---

## Key Features

- **Multi-Instance Management** — Connect and monitor configured standalone Redis instances across logical databases (`DB 0–15`) with per-instance read-only protection
- **Key Browser** — Safe `SCAN`-based browsing with flat/tree namespace navigation
- **Smart Filtering** — Glob pattern matching, exclude patterns, data-type filters, and saved views
- **Full Data Type Support** — String, Hash, List, Set, Sorted Set, Stream with type-aware editors
- **CLI Console** — Interactive Redis CLI with auto-complete, syntax hints, in-memory session history, command safety guards, and `CLI_ENABLED` lockdown toggle
- **Real-time Dashboard** — Live metrics via WebSocket (ops/sec, memory, clients, hit rate)
- **TTL Management** — Visual TTL setting, expiration tracking, and persist actions
- **Bulk Operations** — Mass `UNLINK` delete, TTL updates, and JSON/CSV export
- **Dark/Light Mode** — Modern UI with persistent theme toggle and `Ctrl+K` / `Cmd+K` command palette
- **Docker Ready** — Single-container multi-arch (`amd64` / `arm64`) deployment with environment-based configuration

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Backend | Java 17, Spring Boot 3.5, Spring WebFlux, Lettuce, R2DBC H2 |
| Frontend | React 19, TypeScript, Vite, Tailwind CSS |
| State | Zustand, TanStack Query, TanStack Table |
| API | OpenAPI 3.0 (runtime generation via springdoc-openapi, opt-in / disabled by default), REST + WebSocket |
| Build | Maven (Backend), Vite (Frontend) |
| Testing | JUnit 5, Mockito, Testcontainers, Vitest, Playwright |
| Deploy | Docker, Docker Compose |

---

## Quick Start

### Docker (`docker run` — No Clone Required)

Multi-architecture images (`linux/amd64` and `linux/arm64`) are published to GHCR on every release:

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

### Docker Compose (RediBoard + Local Redis)

```yaml
services:
  rediboard:
    image: ghcr.io/mcakar-dev/rediboard:latest
    ports:
      - "127.0.0.1:8080:8080"
    environment:
      - REDIS_INSTANCES_0_NAME=Local Redis
      - REDIS_INSTANCES_0_HOST=redis
      - REDIS_INSTANCES_0_PORT=6379
      - CLI_ENABLED=true
    volumes:
      - rediboard-data:/app/data
    depends_on:
      - redis

  redis:
    image: redis:7-alpine
    volumes:
      - redis-data:/data

volumes:
  rediboard-data:
  redis-data:
```

```bash
docker compose -f docker/docker-compose.yml up -d
```

Open [http://localhost:8080](http://localhost:8080) to access the RediBoard web UI. (OpenAPI / Swagger UI is disabled by default; enable via `SPRINGDOC_API_DOCS_ENABLED=true SPRINGDOC_SWAGGER_UI_ENABLED=true` to inspect `/swagger-ui.html`.)

For standalone Compose setups, host/network/TLS topologies, `/app/data` non-root permissions (`65532`), all environment variables, and production hardening, see the **[Docker Deployment & Configuration Guide](docs/DOCKER.md)**.

### Local Development

```bash
# Backend
cd rediboard-server
mvn spring-boot:run

# Frontend
cd rediboard-web
npm install
npm run dev

# Optional: Populate Redis with test data across all 6 data types (see docs/TEST_DATA.md)
./scripts/seed-redis.sh --reset
```

---

## Documentation

| Document | Description |
|----------|-------------|
| [Docker Guide](docs/DOCKER.md) | Complete `docker run` / Compose setup, topologies, env vars, persistence, and hardening |
| [Architecture](docs/ARCHITECTURE.md) | System architecture, module structure, design decisions |
| [Roadmap](docs/ROADMAP.md) | Feature roadmap with phases and status tracking |
| [User Stories](docs/USER_STORIES.md) | Vertical-slice INVEST user stories (`US-001` – `US-012`) |
| [Development Guide](docs/DEVELOPMENT.md) | Local setup, build, test, and contribution workflow |
| [API Reference](docs/API.md) | REST and WebSocket API documentation |
| [Test Data & Seeding](docs/TEST_DATA.md) | Resetting Redis and populating realistic multi-type test data |
| [ADR Index](docs/adr/README.md) | Architecture Decision Records |
| [Changelog](CHANGELOG.md) | Release history and changes |

---

## Project Status

✅ **v0.3.0 — Phase 1 MVP Complete, Hardened & UI/UX Refreshed** (`US-001` through `US-012` delivered, followed by security, performance, Clean Architecture, DevOps hardening, and a full UI/UX overhaul). Cluster/Sentinel and Helm charts are planned for Phase 2 — see [Roadmap](docs/ROADMAP.md).

---

## Security

RediBoard runs **without authentication by default**. It's built to run on `localhost` or inside a trusted network to solve day-to-day Redis browsing/ops problems first. Authentication is planned as an **optional** feature in a later phase and will never be required for local, single-user use.

⚠️ Do not expose an unauthenticated instance to an untrusted network. If you need to reach RediBoard beyond `localhost` before authentication ships, put it behind a reverse proxy with its own access control (basic auth, VPN, SSO gateway, etc.).

---

## Contributing

Contributions are welcome! Please read the [Development Guide](docs/DEVELOPMENT.md) before submitting a PR.

---

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.

---

## Built With

- [Spring Boot](https://spring.io/projects/spring-boot) — Reactive backend with WebFlux
- [React](https://react.dev/) — Modern frontend with TypeScript
- [Tailwind CSS](https://tailwindcss.com/) — Utility-first styling with targeted Radix UI primitives (`popover`, `dropdown-menu`) and Lucide icons (see [ADR-012](docs/adr/012-hand-built-tailwind-components.md))
