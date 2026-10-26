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
    ├── InstanceNotFoundException.java
    ├── ConnectionException.java
    ├── KeyNotFoundException.java
    ├── ReadOnlyInstanceException.java
    ├── DangerousCommandException.java
    └── GlobalExceptionHandler.java  # @RestControllerAdvice
```

### rediboard-web (Frontend)

```
src/
├── components/                  # Shared UI Components (hand-built with Tailwind CSS, see ADR-012 — no component library)
│   ├── layout/                  # Header, Sidebar, Breadcrumb, StatusBar, AppLayout
│   ├── data-table/              # Generic data table with TanStack Table
│   ├── key-editor/             # Type-aware key value editors
│   │   ├── StringEditor.tsx
│   │   ├── HashEditor.tsx
│   │   ├── ListEditor.tsx
│   │   ├── SetEditor.tsx
│   │   ├── SortedSetEditor.tsx
│   │   └── StreamViewer.tsx
│   └── common/                  # Shared utilities (ConfirmDialog, ToastContainer, CommandPalette, StatusBadge)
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
│   ├── useInstances.ts
│   ├── useKeyScan.ts
│   ├── useStringKey.ts
│   ├── useWebSocket.ts
│   └── useTheme.ts             # Syncs uiStore's theme to the `dark` class on <html>, called once at the App root
│
├── stores/                     # Zustand State Stores
│   ├── instanceStore.ts        # activeInstanceId, activeDatabase (0-15)
│   ├── keyStore.ts
│   └── uiStore.ts              # theme, sidebarOpen, toasts
│
├── lib/                        # Utilities
│   ├── constants.ts
│   ├── formatters.ts
│   ├── validators.ts
│   └── dialog.ts               # syncDialogOpenState/isClickOutsideDialog helpers for native <dialog>-based components
│
├── App.tsx                     # BrowserRouter + Routes, mounts CommandPalette/ToastContainer at the root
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
- Key list requests run an **adaptive `SCAN` loop** (up to a bounded iteration cap) so sparse keyspaces still return a meaningful page without hundreds of HTTP round-trips.
- Key list pages pipeline `TYPE` and `PTTL` in a single batch and defer `MEMORY USAGE key SAMPLES 5` to the single-key detail endpoint (`GET /api/instances/{id}/databases/{db}/key?name=...`).
- Single-key operations pass the key name as a query parameter (`?name=...`) rather than a path variable to safely handle keys containing `/` (`%2F`) or binary sequences.

### 3. Code-First API (springdoc-openapi)

Controllers are written by hand directly against Spring WebFlux. `springdoc-openapi` introspects the annotated controllers and generates the OpenAPI spec at runtime (`/api-docs`, `/swagger-ui.html`) — that generated spec is the canonical machine-readable contract, since it always reflects the real code. [docs/API.md](API.md) remains the hand-maintained human-readable reference. See [ADR-010](adr/010-code-first-api.md) (supersedes [ADR-005](adr/005-contract-first-api.md)).

### 4. Multi-Instance & Multi-Database Connection Management

```
RedisConnectionManager
├── manages Map<connectionKey, LettuceConnection>
├── lazy connection initialization (bounded queue + REJECT_COMMANDS when disconnected)
├── 5s status debounce cache + 5s failed-connection cooldown
├── per-(instanceId, database) connection isolation (ADR-013)
└── graceful disconnection on replacement and shutdown
```

Each Redis instance has its own isolated Lettuce connection, keyed by its `host:port/database` (not its display name, so two instances with the same display name never collide). The `RedisConnectionManager` maintains a registry of connections, creating them lazily on first access with a bounded request queue (`256`) and `REJECT_COMMANDS` disconnected behavior. Health checking is debounced with a 5s status cache TTL. When multi-database key browsing is active ([ADR-013](adr/013-database-scoped-connections-and-binary-safe-keys.md)), connections are isolated per `(instanceId, dbIndex)` rather than issuing `SELECT` on a shared connection.

### 5. Frontend Feature-Based Architecture

Instead of grouping by technical concern (all components together, all hooks together), the frontend uses **feature-based modules** where each feature owns its components, hooks, and logic. Shared components live in `components/`. Client-side routing (`react-router-dom`) was added once the app grew beyond a single page — `AppLayout` composes `Header`/`Sidebar`/`Breadcrumb`/`StatusBar` around a routed `<Outlet />`.

### 6. Type-Aware Key Editors

Each Redis data type has a dedicated editor component. The `KeyEditor` factory selects the correct editor based on the key's type, providing optimized UX for each data structure (table view for Hash, list view for List, etc.).

### 7. Hand-Built UI Components (No Component Library)

Interactive components (`ConfirmDialog`, `ToastContainer`, `CommandPalette`, layout chrome) are hand-built with Tailwind CSS utility classes and native HTML elements/ARIA attributes rather than a component library like Shadcn/ui or Radix UI. See [ADR-012](adr/012-hand-built-tailwind-components.md), which supersedes the original Shadcn/ui choice in [ADR-006](adr/006-ui-library.md).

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
- [User Stories](USER_STORIES.md) — Vertical-slice INVEST user stories
- [Development Guide](DEVELOPMENT.md) — Local setup and build instructions
- [API Reference](API.md) — REST and WebSocket endpoints
- [ADR Index](adr/README.md) — Architecture Decision Records
