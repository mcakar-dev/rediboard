# Architecture — RediBoard

## Overview

RediBoard follows a **monorepo** structure with clear separation between backend and frontend. The architecture is designed around reactive, non-blocking I/O to efficiently handle concurrent Redis connections, real-time metric streaming, and large-scale key browsing.

---

## High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Browser (Client)                         │
│                   React + TypeScript + Vite                     │
│         Tailwind CSS + React Router + TanStack (Query/Table)    │
└──────────────────────┬──────────────────────────────────────────┘
                       │ HTTP (REST) + WebSocket
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Spring Boot 3.x (WebFlux)                    │
│                         Java 17                                 │
│  ┌────────────┐  ┌────────────┐  ┌────────────┐  ┌──────────┐  │
│  │ Controller │  │  Service   │  │   Client   │  │  Config  │  │
│  │   Layer    │──│   Layer    │──│   Layer    │──│  Layer   │  │
│  └────────────┘  └────────────┘  └────────────┘  └──────────┘  │
└──────────────────────┬──────────────────────────────────────────┘
                       │ Lettuce (Reactive)
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│                      Redis Instance(s)                          │
│              Standalone / Cluster / Sentinel                    │
└─────────────────────────────────────────────────────────────────┘
```

---

## Module Structure

```
rediboard/
├── rediboard-server/            # Backend — Spring Boot Maven Module
├── rediboard-web/               # Frontend — React + Vite
├── rediboard-e2e/               # E2E Tests — Playwright
├── docs/                        # Documentation
├── docker/                      # Docker Compose configurations
├── pom.xml                      # Root Maven POM (multi-module)
└── README.md
```

### rediboard-server (Backend)

```
src/main/java/io/github/mcakardev/rediboard/
├── config/                      # Spring Configuration beans
│   ├── AppVersionProvider.java  # Single source of truth for runtime version (BuildProperties)
│   ├── RedisConfig.java         # Shared RedisClient, ClientResources, queue size 2048
│   ├── RedisInstanceProperties.java
│   ├── CliSafetyProperties.java
│   ├── WebSocketConfig.java     # WebSocket endpoint registration (/ws/instances/*/metrics)
│   ├── SecurityHeadersWebFilter.java # CSP, X-Frame-Options, nosniff, Referrer-Policy
│   ├── SpaWebFilter.java        # SPA static routing fallback
│   ├── OpenApiConfig.java       # Swagger/OpenAPI config (disabled by default)
│   └── CorsConfig.java          # CORS settings for frontend
│
├── controller/                  # REST Controllers (thin — delegate to services)
│   ├── InstanceController.java  # /api/instances endpoints
│   ├── KeyController.java       # /api/instances/{id}/databases/{db}/keys & /key
│   ├── HashKeyController.java   # Hash field mutations
│   ├── SetKeyController.java    # Set member mutations
│   ├── ListKeyController.java   # List element mutations
│   ├── ZSetKeyController.java   # Sorted set member mutations
│   ├── StreamKeyController.java # Stream entry mutations
│   ├── CliController.java       # /api/instances/{id}/databases/{db}/cli
│   ├── MonitoringController.java # /api/instances/{id}/info
│   ├── SystemConfigController.java # /api/config (cliEnabled, version)
│   └── ViewController.java      # /api/views endpoints
│
├── repository/                  # Embedded H2 Persistence (R2DBC, offloaded to boundedElastic)
│   ├── SavedViewRepository.java
│   └── R2dbcSavedViewRepository.java
│
├── service/                     # Business Logic
│   ├── InstanceService.java     # + HashKeyService, ListKeyService, SetKeyService, ZSetKeyService,
│   ├── KeyService.java          #   StreamKeyService, SystemConfigService
│   ├── CliService.java
│   ├── MonitoringService.java
│   ├── ViewService.java
│   ├── strategy/                # KeyDetailReaderStrategy implementations (6 types)
│   ├── support/                 # CliCommandSafetyGuard, CliExecutionLimiter, ReactiveServiceExecutor, RedisInfoParser
│   └── impl/                    # Service implementations
│
├── model/                       # Domain Models & DTOs
│   ├── domain/                  # Domain entities & shared constants (CliCommandConstants, InstanceConnectionProbe, ...)
│   ├── dto/                     # Request/Response DTOs
│   │   ├── request/
│   │   └── response/
│   └── enums/                   # Enums (RedisDataType, ConnectionStatus, ErrorCode, CliCommandRisk, ...)
│
├── mapper/                      # MapStruct Mappers (Domain ↔ DTO)
│
├── client/                      # Redis Client Abstraction (zero dependency on service layer)
│   ├── RedisClientFactory.java  # + LettuceRedisClientFactory, LettuceConnection, RedisUriFactory
│   ├── RedisConnectionManager.java  # Manages scoped Lettuce connections, eviction & shutdown guard
│   ├── ReactiveRedisInstanceClient.java # + LettuceReactiveRedisInstanceClient (status & probe)
│   ├── ReactiveRedisKeyClient.java  # + Hash, List, Set, ZSet, Stream, Monitor, Cli clients
│   ├── RedisKeyMetadataHelper.java
│   └── RespCliCommandOutput.java # RESP3 CLI output decoder
│
├── websocket/                   # WebSocket Handlers
│   └── MetricsWebSocketHandler.java # Semaphore-capped metrics sessions
│
├── util/                        # Stateless helpers (SlugUtils, GlobPatternMatcher, CliCommandTokenizer)
│
└── exception/                   # Exception Handling
    ├── RediBoardException.java  # Base exception
    ├── InstanceNotFoundException.java
    ├── ConnectionException.java
    ├── KeyNotFoundException.java
    ├── KeyAlreadyExistsException.java
    ├── SavedViewNotFoundException.java
    ├── ReadOnlyInstanceException.java
    ├── DangerousCommandException.java
    ├── CliDisabledException.java
    ├── CliRateLimitException.java
    └── GlobalExceptionHandler.java  # @RestControllerAdvice
```

### rediboard-web (Frontend)

```
src/
├── components/                  # Shared UI Components (hand-built with Tailwind CSS, see ADR-012 — no component library)
│   ├── layout/                  # Header, Sidebar, Breadcrumb, StatusBar (version & GitHub links), AppLayout
│   ├── data-table/              # Generic data table with TanStack Table + row virtualization (>100 rows)
│   ├── key-editor/              # Type-aware key value editors + ValueInspector + shared KeyEditorPatternFilter
│   │   ├── StringEditor.tsx
│   │   ├── HashEditor.tsx
│   │   ├── ListEditor.tsx
│   │   ├── SetEditor.tsx
│   │   ├── SortedSetEditor.tsx
│   │   └── StreamViewer.tsx
│   └── common/                  # ConfirmDialog, ToastContainer, CommandPalette, StatusBadge, ErrorBoundary
│
├── features/                   # Feature Modules (pages + logic)
│   ├── dashboard/              # Dashboard with KPI cards + charts
│   ├── keys/                   # Key browser, KeyDetailPanel, tree view, filters, export
│   ├── cli/                    # Interactive CLI console with autocomplete, in-memory history & safety guard
│   ├── views/                  # Saved views management (SavedViewsView, SavedViewsGrid, SavedViewShared)
│   └── settings/               # Instance management, preferences
│
├── api/                        # Hand-written fetch API client (unified 30s timeout) + types (ADR-010)
│
├── hooks/                      # Custom React Hooks
│   ├── useInstances.ts
│   ├── useKeyScan.ts
│   ├── useStringKey.ts         # + useCollectionKey, useOrderedKey, useStreamKey
│   ├── useMonitoring.ts        # REST INFO + WebSocket metrics stream with exponential backoff reconnect
│   ├── useCli.ts               # + useSavedViews, useSystemConfig
│   ├── useClipboardCopy.ts     # + useExpandableSet, useResolvedInstanceRoute
│   └── useTheme.ts             # Syncs uiStore's theme to the `dark` class on <html>
│
├── stores/                     # Zustand State Stores
│   ├── instanceStore.ts        # activeInstanceId, activeDatabase (0-15)
│   └── uiStore.ts              # theme, sidebarOpen, toasts
│
├── lib/                        # Utilities
│   ├── dialog.ts               # syncDialogOpenState/isClickOutsideDialog helpers for native <dialog>
│   ├── errors.ts               # ApiError message & 404 detection helpers
│   ├── formatters.ts           # formatBytes, formatTtl shared across components and features
│   └── json.ts                 # formatJsonString, minifyJsonString helpers
│
├── App.tsx                     # Root ErrorBoundary, React.lazy() + Suspense routes, 4xx-aware query retry
├── main.tsx
└── index.css                   # Tailwind CSS base + dark-mode custom variant
```

---

## Key Architecture Decisions

### 1. Reactive Backend (Spring WebFlux)

The backend uses Spring WebFlux instead of Spring MVC for:

- **Non-blocking I/O**: Redis operations return `Mono<T>` and `Flux<T>`, preventing thread starvation under load
- **WebSocket support**: Native reactive WebSocket for real-time metrics streaming
- **Backpressure**: Reactive streams handle large SCAN result sets without memory overflow
- **Alignment with Lettuce**: Lettuce is a reactive Redis client — using WebFlux avoids blocking bridges

### 2. SCAN-First Policy & Adaptive Pipelining

All key browsing operations use `SCAN` instead of `KEYS`. This is enforced at the client layer — there is no code path that executes `KEYS *` against a Redis instance. The CLI console intercepts `KEYS` commands and warns the user.
Per [ADR-013](adr/013-database-scoped-connections-and-binary-safe-keys.md):
- Key list requests run an **adaptive `SCAN` loop** (up to `MAX_SCAN_ITERATIONS = 20`, `FILTERED_SCAN_BATCH_SIZE = 500`, `MAX_METADATA_FETCHES_PER_SCAN = 1000`, with `O(k)` page accumulation and an `O(1)` exact-key lookup fast-path evaluating `excludePattern` in O(1) and fetching `TYPE` + `PTTL` whenever `cursor=0` has no glob wildcards).
- Key list pages pipeline `TYPE` and `PTTL` with bounded concurrency (`METADATA_CONCURRENCY = 32`) and defer `MEMORY USAGE key SAMPLES 5` to the single-key detail endpoint (`GET /api/instances/{id}/databases/{db}/key?name=...`).
- Single-key operations pass the key name as a query parameter (`?name=...`) rather than a path variable to safely handle keys containing `/` (`%2F`), enforce a 10 MB hard cap on `force=true` strings and collection/stream pages (alongside a 4 MB adaptive page byte budget across Hash/Set/List/ZSet/Stream reads), use `SET NX` on create (`409 KEY_ALREADY_EXISTS`), and `KEEPTTL` on update when `ttl` is omitted.

### 3. Code-First API (springdoc-openapi, Opt-In)

Controllers are written by hand directly against Spring WebFlux. `springdoc-openapi` can introspect the annotated controllers at runtime (`/api-docs`, `/swagger-ui.html`), disabled by default (`SPRINGDOC_*_ENABLED=false`) and enabled explicitly for local API inspection. [docs/API.md](API.md) remains the hand-maintained human-readable reference. See [ADR-010](adr/010-code-first-api.md) (supersedes [ADR-005](adr/005-contract-first-api.md)).

### 4. Multi-Instance & Multi-Database Connection Management

```
RedisConnectionManager (backed by single shared RedisClient bean)
├── manages Map<connectionKey, Mono<LettuceConnection>>
├── lazy connection initialization (requestQueueSize=2048 + REJECT_COMMANDS)
├── dead-connection detection/eviction & reconnect + shutdown lifecycle lock
├── 5s status debounce cache + 5s failed-connection cooldown
├── per-(instanceId, database) + isolated cli: connection scopes (ADR-013)
└── graceful disconnection on replacement and shutdown
```

A single shared Lettuce `RedisClient` bean (`RedisConfig`, `requestQueueSize=2048`, 2s connect / 30s command timeouts) backs `RedisConnectionManager`. Connections are keyed by `connectionPoolKey()` (`host:port/database|ssl=...|user=...`) plus a dedicated `cli:` scope for console commands, lazily initialized, validated for liveness (`isOpen()` eviction & reconnect), and asynchronously closed cleanly under `lifecycleLock` snapshots on shutdown. Health checking is debounced with a 5s status cache TTL. `InstanceServiceImpl` depends on the `ReactiveRedisInstanceClient` abstraction and shared `RedisInfoParser` rather than Lettuce directly.

### 5. Frontend Feature-Based Architecture

Instead of grouping by technical concern, the frontend uses **feature-based modules** (`features/*`) paired with shared presentation components (`components/*`), cross-cutting hooks (`hooks/*`), and pure utilities (`lib/*`). `components/*` never import upward from `features/*`. Client-side routing uses `React.lazy()` + `<Suspense>` behind a root `<ErrorBoundary>`, with `AppLayout` composing `Header`/`Sidebar`/`Breadcrumb`/`StatusBar` around `<Outlet />`.

### 6. Type-Aware Key Editors & Virtualized Tables

Each Redis data type has a dedicated editor composed via `KeyDetailPanel` and `KeyTypeEditorSwitch` (`StringEditor`, `HashEditor`, `ListEditor`, `SetEditor`, `SortedSetEditor`, `StreamViewer`). Large key tables in `DataTable` enable built-in vertical row windowing above `100` rows.

### 7. Hand-Built UI Components & HTTP/H2 Hardening

Interactive components (`ConfirmDialog`, `ToastContainer`, `CommandPalette`, layout chrome) are hand-built with Tailwind CSS utility classes and native HTML elements/ARIA attributes (see [ADR-012](adr/012-hand-built-tailwind-components.md)). Backend responses enforce security headers (`SecurityHeadersWebFilter`), embedded H2 calls offload blocking file I/O to `Schedulers.boundedElastic()` with graceful `GET /api/views` degradation ([ADR-007](adr/007-embedded-persistence.md)), and CLI execution decodes RESP3 responses (`RespCliCommandOutput`).

---

## Communication Patterns

### REST API

Standard request-response for CRUD operations, key browsing, CLI execution.

### WebSocket

Persistent connections for:
- **Metrics**: `INFO` stats pushed every `5s` by default via shared `publish().refCount(1)` stream, capped at `MONITORING_MAX_WS_SESSIONS` (`100`)
- **Pub/Sub**: *(Planned — Phase 2)*

### Data Flow

```
User Action → React Component → TanStack Query → Hand-written Fetch Client → REST API
                                                                      │
                                                                      ▼
                                                               Spring Controller
                                                                      │
                                                                      ▼
                                                               Service Layer
                                                                      │
                                                                      ▼
                                                          RedisConnectionManager
                                                                      │
                                                                      ▼
                                                              Lettuce Client
                                                                      │
                                                                      ▼
                                                              Redis Instance
```

---

## Deployment Architecture

### Docker Compose (Development / Small Teams)

```
┌─────────────────────────────────────────┐
│              Docker Host                │
│                                         │
│  ┌─────────────┐    ┌───────────────┐   │
│  │  RediBoard  │───▶│    Redis      │   │
│  │  (Port 8080)│    │  (Port 6379)  │   │
│  └─────────────┘    └───────────────┘   │
│                                         │
└─────────────────────────────────────────┘
```

### Kubernetes (Production)

```
┌──────────────────────────────────────────────────┐
│                  Kubernetes Cluster               │
│                                                   │
│  ┌────────────┐     ┌──────────────────────────┐  │
│  │  Ingress   │────▶│  RediBoard Deployment    │  │
│  │            │     │  (Replicas: N)           │  │
│  └────────────┘     └───────────┬──────────────┘  │
│                                 │                 │
│                     ┌───────────▼──────────────┐  │
│                     │  Redis (External/        │  │
│                     │  In-cluster Service)     │  │
│                     └──────────────────────────┘  │
└──────────────────────────────────────────────────┘
```

---

## Related Documents

- [Roadmap](ROADMAP.md) — Feature phases and status
- [User Stories](USER_STORIES.md) — Vertical-slice INVEST user stories
- [Development Guide](DEVELOPMENT.md) — Local setup and build instructions
- [API Reference](API.md) — REST and WebSocket endpoints
- [ADR Index](adr/README.md) — Architecture Decision Records
