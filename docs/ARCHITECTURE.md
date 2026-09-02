# Architecture — RediBoard

## Overview

RediBoard follows a **monorepo** structure with clear separation between backend and frontend. The architecture is designed around reactive, non-blocking I/O to efficiently handle concurrent Redis connections, real-time metric streaming, and large-scale key browsing.

---

## High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Browser (Client)                         │
│                   React + TypeScript + Vite                     │
│              Shadcn/ui + Tailwind CSS + TanStack                │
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
├── helm/                        # Kubernetes Helm Charts
├── pom.xml                      # Root Maven POM (multi-module)
└── README.md
```

### rediboard-server (Backend)

```
src/main/java/io/github/mcakardev/rediboard/
├── config/                      # Spring Configuration beans
│   ├── RedisConfig.java         # Redis connection factory & Lettuce config
│   ├── WebSocketConfig.java     # WebSocket endpoint registration
│   ├── OpenApiConfig.java       # Swagger/OpenAPI configuration
│   └── CorsConfig.java         # CORS settings for frontend
│
├── controller/                  # REST Controllers (thin — delegate to services)
│   ├── InstanceController.java  # /api/instances endpoints
│   ├── KeyController.java       # /api/instances/{id}/databases/{db}/keys
│   ├── CliController.java       # /api/instances/{id}/databases/{db}/cli
│   ├── MonitoringController.java # /api/instances/{id}/info, /slowlog, /memory
│   └── ViewController.java     # /api/views endpoints
│
├── service/                     # Business Logic
│   ├── InstanceService.java     # Interface
│   ├── KeyService.java          # Interface
│   ├── CliService.java          # Interface
│   ├── MonitoringService.java   # Interface
│   ├── ViewService.java         # Interface
│   └── impl/                   # Implementations
│
├── model/                       # Domain Models & DTOs
│   ├── domain/                  # Domain entities
│   │   ├── RedisInstance.java
│   │   ├── RedisKey.java
│   │   └── SavedView.java
│   ├── dto/                     # Request/Response DTOs
│   │   ├── request/
│   │   └── response/
│   └── enums/                   # Enums (DataType, ConnectionStatus, etc.)
│
├── mapper/                      # MapStruct Mappers (Domain ↔ DTO)
│
├── client/                      # Redis Client Abstraction
│   ├── RedisConnectionManager.java  # Manages Lettuce connections per instance
│   ├── ReactiveRedisKeyClient.java  # SCAN, GET, SET, DEL operations
│   ├── ReactiveRedisStreamClient.java
│   └── ReactiveRedisMonitorClient.java
│
├── websocket/                   # WebSocket Handlers
│   ├── MetricsWebSocketHandler.java
│   └── PubSubWebSocketHandler.java
│
├── util/                        # Small stateless helpers (e.g. SlugUtils for instance IDs)
│
└── exception/                   # Exception Handling
    ├── RediBoardException.java  # Base exception
    ├── ConnectionException.java
    ├── KeyNotFoundException.java
    ├── DangerousCommandException.java
    └── GlobalExceptionHandler.java  # @ControllerAdvice
```

### rediboard-web (Frontend)

```
src/
├── components/                  # Shared UI Components
│   ├── ui/                     # Shadcn/ui components
│   ├── layout/                 # Header, Sidebar, Footer, StatusBar
│   ├── data-table/             # Generic data table with TanStack Table
│   ├── key-editor/             # Type-aware key value editors
│   │   ├── StringEditor.tsx
│   │   ├── HashEditor.tsx
│   │   ├── ListEditor.tsx
│   │   ├── SetEditor.tsx
│   │   ├── SortedSetEditor.tsx
│   │   └── StreamViewer.tsx
│   └── common/                 # Shared utilities (ConfirmDialog, Toast, etc.)
│
├── features/                   # Feature Modules (pages + logic)
│   ├── dashboard/              # Dashboard with KPI cards + charts
│   ├── keys/                   # Key browser, tree view, filters
│   ├── cli/                    # Command console with Monaco Editor
│   ├── monitoring/             # Real-time metrics
│   ├── views/                  # Saved views management
│   └── settings/               # Instance management, preferences
│
├── api/                        # Hand-written API client (fetch) + TanStack Query hooks (ADR-010 — no codegen)
│
├── hooks/                      # Custom React Hooks
│   ├── useRedisInstance.ts
│   ├── useKeySearch.ts
│   ├── useWebSocket.ts
│   └── useTheme.ts
│
├── stores/                     # Zustand State Stores
│   ├── instanceStore.ts
│   ├── keyStore.ts
│   └── uiStore.ts
│
├── lib/                        # Utilities
│   ├── constants.ts
│   ├── formatters.ts
│   └── validators.ts
│
├── App.tsx
├── main.tsx
└── index.css                   # Tailwind CSS base
```

---

## Key Architecture Decisions

### 1. Reactive Backend (Spring WebFlux)

The backend uses Spring WebFlux instead of Spring MVC for:

- **Non-blocking I/O**: Redis operations return `Mono<T>` and `Flux<T>`, preventing thread starvation under load
- **WebSocket support**: Native reactive WebSocket for real-time metrics streaming
- **Backpressure**: Reactive streams handle large SCAN result sets without memory overflow
- **Alignment with Lettuce**: Lettuce is a reactive Redis client — using WebFlux avoids blocking bridges

### 2. SCAN-First Policy

All key browsing operations use `SCAN` instead of `KEYS`. This is enforced at the client layer — there is no code path that executes `KEYS *` against a Redis instance. The CLI console intercepts `KEYS` commands and warns the user.

### 3. Code-First API (springdoc-openapi)

Controllers are written by hand directly against Spring WebFlux. `springdoc-openapi` introspects the annotated controllers and generates the OpenAPI spec at runtime (`/api-docs`, `/swagger-ui.html`) — that generated spec is the canonical machine-readable contract, since it always reflects the real code. [docs/API.md](API.md) remains the hand-maintained human-readable reference. See [ADR-010](adr/010-code-first-api.md) (supersedes [ADR-005](adr/005-contract-first-api.md)).

### 4. Multi-Instance Connection Management

```
RedisConnectionManager
├── manages Map<connectionKey, LettuceConnection>
├── lazy connection initialization
├── health check polling
├── connection pooling per instance
└── graceful disconnection
```

Each Redis instance has its own isolated Lettuce connection, keyed by its `host:port/database` (not its display name, so two instances with the same display name never collide). The `RedisConnectionManager` maintains a registry of connections, creating them lazily on first access. Health checking is currently on-demand (a `PING` per `GET /api/instances` call) — periodic background polling is still pending, see [ROADMAP.md](ROADMAP.md).

### 5. Frontend Feature-Based Architecture

Instead of grouping by technical concern (all components together, all hooks together), the frontend uses **feature-based modules** where each feature owns its components, hooks, and logic. Shared components live in `components/`.

### 6. Type-Aware Key Editors

Each Redis data type has a dedicated editor component. The `KeyEditor` factory selects the correct editor based on the key's type, providing optimized UX for each data structure (table view for Hash, list view for List, etc.).

---

## Communication Patterns

### REST API

Standard request-response for CRUD operations, key browsing, CLI execution.

### WebSocket

Persistent connections for:
- **Metrics**: `INFO` stats pushed every N seconds
- **Pub/Sub**: Real-time message monitoring

### Data Flow

```
User Action → React Component → TanStack Query → OpenAPI Client → REST API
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
- [Development Guide](DEVELOPMENT.md) — Local setup and build instructions
- [API Reference](API.md) — REST and WebSocket endpoints
- [ADR Index](adr/README.md) — Architecture Decision Records
