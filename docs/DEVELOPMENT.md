# Development Guide — RediBoard

## Prerequisites

| Tool | Version | Purpose |
|------|---------|---------|
| **Java** | 17+ | Backend runtime |
| **Maven** | 3.9+ | Backend build |
| **Node.js** | 20.19+ / 22.12+ | Frontend runtime |
| **npm** | 9+ | Frontend package management |
| **Docker** | 24+ | Redis instances for development |
| **Docker Compose** | 2.x | Local development environment |

---

## Getting Started

### 1. Clone the Repository

```bash
git clone https://github.com/mcakar-dev/rediboard.git
cd rediboard
```

### 2. Start Redis (Docker)

```bash
docker compose -f docker/docker-compose.dev.yml up -d
```

This starts a Redis 7 instance on `localhost:6379`.

### 3. Run Backend

```bash
cd rediboard-server
mvn spring-boot:run
```

Backend starts at `http://localhost:8080`.

### 4. Run Frontend

```bash
cd rediboard-web
npm install
npm run dev
```

Frontend starts at `http://localhost:5173` with proxy to backend.

### 5. Seed / Reset Test Data (Optional)

To wipe and populate Redis with synthetic test data across all 6 data types (`string`, `hash`, `list`, `set`, `zset`, `stream`) across logical databases (`DB 0–2`):

```bash
# Reset all data and populate default test dataset:
./scripts/seed-redis.sh --reset

# When running via Docker Compose (no local redis-cli required):
./scripts/seed-redis.sh --docker --reset

# Only wipe (FLUSHALL ASYNC) without seeding:
./scripts/seed-redis.sh --reset-only

# Generate large dataset (~1,000+ keys across all types):
./scripts/seed-redis.sh --scale large --reset
```

For the complete keyspace catalog, data type distribution, and TTL specifications, see the [Test Data & Seeding Guide](TEST_DATA.md).

---

## Project Structure

```
rediboard/
├── rediboard-server/        # Spring Boot Backend
├── rediboard-web/           # React Frontend
├── rediboard-e2e/           # E2E Tests
├── docs/                    # Documentation
├── docker/                  # Docker Compose files
│   ├── docker-compose.dev.yml    # Development (Redis only)
│   ├── docker-compose.yml        # Full stack
│   └── docker-compose.standalone.yml # Standalone app connecting to external Redis
├── pom.xml                  # Root Maven POM
└── README.md
```

---

## Build

### Full Project Build

Build frontend assets first so `maven-resources-plugin` bundles `rediboard-web/dist` into `rediboard-server`:

```bash
cd rediboard-web && npm ci && npm run build && cd ..
mvn clean package
```

The backend is built via Maven (`rediboard-server`), and the frontend is built independently via npm/Vite (`rediboard-web`). In development, the Vite dev server proxies API requests to `http://localhost:8080`.

### Backend Only

```bash
cd rediboard-server
mvn clean package
```

### Frontend Only

```bash
cd rediboard-web
npm run build
```

---

## Testing

### Backend Unit Tests

```bash
cd rediboard-server
mvn test
```

- **Framework**: JUnit 5 + AssertJ + Mockito
- **Naming**: `given_when_then` convention
- **Coverage**: JaCoCo enforces 100% line coverage and ≥ 95% branch coverage on `mvn verify` (see `rediboard-server/pom.xml`)

### Backend Integration Tests

```bash
cd rediboard-server
mvn verify
```

- **Framework**: Testcontainers (spins up real Redis in Docker), run via the normal Surefire `test` phase alongside unit tests — no separate profile
- **Scope**: Redis client operations, API endpoints

### Frontend Unit Tests

```bash
cd rediboard-web
npm test
npm run test:coverage
```

- **Framework**: Vitest + React Testing Library
- **Coverage**: `npm run test:coverage` enforces 100% statements/branches/functions/lines (see `vite.config.ts`)

### E2E & Script Tests

```bash
# Typecheck E2E specs (after rediboard-web npm ci)
cd rediboard-e2e && npm run typecheck

# Start full stack (or bundled jar / docker compose on :8080)
docker compose -f docker/docker-compose.yml up -d --build
cd rediboard-e2e
npm test
# Optional: verify CLI lockdown mode against container booted with CLI_ENABLED=false
npm run test:cli-disabled

# Verify seed script syntax, ShellCheck, and unit tests
bash -n scripts/seed-redis.sh scripts/test_seed-redis.sh
shellcheck -s bash scripts/seed-redis.sh scripts/test_seed-redis.sh
bash scripts/test_seed-redis.sh
```

- **Framework**: Playwright
- **Default Target**: Single-container bundled server at `http://localhost:8080` (override with `E2E_BASE_URL=http://localhost:5173` for Vite dev mode)

### Run All Tests

```bash
mvn clean verify
cd rediboard-web && npm test
cd rediboard-e2e && npx playwright test
```

---

## Code Style & Conventions

### Java (Backend)

- **Architecture**: Clean Architecture (Controller → Service → Client)
- **DI**: Constructor injection via `@RequiredArgsConstructor` (Lombok)
- **Exceptions**: Specific exceptions only — no generic `catch (Exception e)`
- **Lombok**: `@Getter`, `@Setter`, `@Builder`, `@RequiredArgsConstructor` allowed
- **No magic literals**: Extract to `private static final` constants or Enums
- **No static imports**: Use class names for clarity
- **No inline comments**: Refactor complex logic into well-named methods

### TypeScript (Frontend)

- **Components**: Functional components with hooks
- **State**: Zustand for global state, React state for local
- **Data fetching**: TanStack Query — no raw `fetch` or `useEffect` for data
- **Styling**: Tailwind CSS utility classes — no CSS modules or styled-components
- **File naming**: PascalCase for components (`KeyBrowser.tsx`), camelCase for utilities (`formatters.ts`)

### Git

- **Branch naming**: `feature/key-browser`, `fix/connection-timeout`, `docs/architecture`
- **Commit messages**: Conventional Commits (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`)
- **PR process**: All PRs require passing CI (build + test + lint)

---

## Docker

### Build Docker Image

```bash
# Recommended: multi-stage Dockerfile (includes HEALTHCHECK, BuildKit cache mounts, non-root UID 65532)
docker build -t rediboard:local .

# Alternative: Jib local Docker build (bundles rediboard-web/dist if already built)
cd rediboard-web && npm ci && npm run build && cd ..
mvn -pl rediboard-server clean package jib:dockerBuild
```

### Run with Docker Compose

#### 1. Full Stack (RediBoard + Local Redis Container)

Runs both RediBoard and a local Redis 7 instance together on port `8080`:

```bash
docker compose -f docker/docker-compose.yml up -d --build
```

#### 2. Standalone RediBoard (Connecting to External / Other Compose Redis)

Runs only the unified RediBoard application (bound to loopback `127.0.0.1:${SERVER_PORT:-8080}:8080`), connecting to Redis running in another local Docker Compose stack (`host.docker.internal`) and optional remote Redis servers:

**Using an `.env` file:**

```bash
# 1. Copy the standalone environment template
cp docker/.env.standalone.example docker/.env

# 2. Run RediBoard with the --env-file parameter
docker compose --env-file docker/.env -f docker/docker-compose.standalone.yml up -d --build
```

**Using inline environment variables:**

> Note: To register the optional remote second instance (`REDIS_INSTANCES_1_*`), first uncomment the `REDIS_INSTANCES_1_*` block in `docker/docker-compose.standalone.yml`.

```bash
LOCAL_REDIS_PORT=6379 \
REMOTE_REDIS_NAME="Remote Redis" \
REMOTE_REDIS_HOST="remote.redis.example.com" \
docker compose -f docker/docker-compose.standalone.yml up -d --build
```

### Environment Variables

For complete Docker deployment topologies, `/app/data` persistence (`65532:65532`), reverse-proxy WebSocket forwarding, and hardening defaults, see the [Docker Deployment & Configuration Guide](DOCKER.md).

| Variable | Default | Description |
|----------|---------|-------------|
| `SERVER_PORT` | `8080` | Application port |
| `REDIS_INSTANCES_0_NAME` | `Local Redis` | Display name for first instance |
| `REDIS_INSTANCES_0_HOST` | `localhost` | Redis host |
| `REDIS_INSTANCES_0_PORT` | `6379` | Redis port |
| `REDIS_INSTANCES_0_USERNAME` | — | Redis ACL username (optional) |
| `REDIS_INSTANCES_0_PASSWORD` | — | Redis password (optional) |
| `REDIS_INSTANCES_0_DATABASE` | `0` | Default database (`0`–`15`) |
| `REDIS_INSTANCES_0_SSL` | `false` | Enable TLS/SSL |
| `REDIS_INSTANCES_0_READONLY` | `false` | Enforce per-instance read-only mode (blocks all write/mutation commands) |
| `SPRINGDOC_API_DOCS_ENABLED` | `false` | Enable `/api-docs` OpenAPI spec endpoint (opt-in) |
| `SPRINGDOC_SWAGGER_UI_ENABLED` | `false` | Enable `/swagger-ui.html` UI endpoint (opt-in) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | Comma-separated list of allowed CORS origins for `/api/**` and `/ws/**` |
| `MONITORING_METRICS_INTERVAL` | `5s` | Interval for WebSocket dashboard metric snapshots |
| `MONITORING_MAX_WS_SESSIONS` | `100` | Maximum concurrent WebSocket monitoring sessions (`1013` close status on overflow) |
| `CLI_ENABLED` | `true` | Enable/disable interactive CLI console backend API (`403 CLI_DISABLED`) and UI routes |
| `CLI_ALLOWLIST_ENABLED` | `false` | Restrict CLI execution strictly to allowlisted read-only commands |
| `REDIBOARD_CLI_ALLOWED_COMMANDS` | *(48 built-in commands)* | Comma-separated uppercase override when `CLI_ALLOWLIST_ENABLED=true` |
| `CLI_MAX_CONCURRENT` | `2` | Maximum concurrent CLI commands per Redis instance |
| `CLI_MAX_REQUESTS_PER_WINDOW` | `30` | Maximum CLI command requests per rate-limit window |
| `CLI_RATE_WINDOW` | `10s` | Rate-limit sliding window duration for CLI commands |

Multiple instances: increment the index (`REDIS_INSTANCES_1_*`, `REDIS_INSTANCES_2_*`, etc.)

---

## Useful Commands

```bash
# Run full backend verification (tests + 100% JaCoCo coverage check) and frontend lint
mvn verify
cd rediboard-web && npm run lint

# Run single test class
mvn -pl rediboard-server test -Dtest=InstanceServiceImplTest

# Run frontend in test watch mode
cd rediboard-web && npm run test:watch
```

---

## Related Documents

- [Docker Guide](DOCKER.md) — `docker run` / Compose setups, persistence, env vars, and hardening
- [Architecture](ARCHITECTURE.md) — System design and module structure
- [Roadmap](ROADMAP.md) — Feature status and planning
- [User Stories](USER_STORIES.md) — Vertical-slice INVEST user stories
- [API Reference](API.md) — REST and WebSocket endpoints
- [Test Data & Seeding](TEST_DATA.md) — Redis test dataset architecture and script usage
