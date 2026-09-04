# Roadmap — RediBoard

## Status Legend

| Icon | Status |
|------|--------|
| ⬜ | Not Started |
| 🔵 | In Progress |
| ✅ | Completed |
| ⏸️ | Paused |

---

## Phase 1 — Core MVP

> **Goal**: A functional, deployable Redis management UI covering key browsing, CLI, and real-time monitoring. Runs unauthenticated on `localhost`/trusted networks by default (see [ADR-009](adr/009-optional-authentication.md)).
>
> **Status**: 🔵 In Progress

### Non-Functional Targets

| Target | Threshold |
|--------|-----------|
| Key listing responsiveness | SCAN page (100 keys) returned in < 200ms against local Redis |
| Large collection browsing | Any single key's value browsable without loading more than one page (~100 fields/members) into memory at once (see [ADR-004](adr/004-scan-first-policy.md)) |
| Instance count | No hard limit; UI stays responsive with 10+ statically configured instances |
| Startup | App usable within 5s of container start (excluding Redis connection latency) |

### Infrastructure & Setup

| Status | Task |
|--------|------|
| 🔵 | Project scaffolding (Maven multi-module, React + Vite) |
| ✅ | CI/CD pipeline (GitHub Actions: build, test, lint) |
| ✅ | Docker Compose development environment |
| ✅ | OpenAPI spec generated at runtime via springdoc-openapi, no hand-maintained spec file (see [ADR-010](adr/010-code-first-api.md)) |
| ✅ | Docker image build with Jib Maven Plugin |
| ✅ | `rediboard-e2e` Playwright project scaffolding |

### Multi-Instance Connection Management

| Status | Task |
|--------|------|
| ✅ | Redis connection configuration model (`application.yml` + env vars, **static** — defined before startup, no runtime "add instance" UI) |
| ✅ | `RedisConnectionManager` — Lettuce reactive connection registry |
| ✅ | Standalone instance support |
| ⬜ | Cluster instance support |
| ⬜ | Sentinel instance support |
| 🔵 | Connection health check (periodic ping) — on-demand PING per list call implemented; periodic background polling not yet |
| ⬜ | TLS/SSL support |
| ⬜ | SSH Tunnel support |
| 🔵 | Per-instance read-only mode flag (`REDIS_INSTANCES_n_READONLY`, see [ADR-008](adr/008-command-safety-model.md)) — bound from config; enforcement pending CLI/command-safety work |
| ✅ | Instance list API (read-only, reflects static config) + UI — `GET /api/instances` implemented; frontend renders a real table (name, host, port, mode, read-only, status badge) via TanStack Table |

### Key Browser & Management

> **Before starting this section:** adopt Radix UI primitives (directly, or via Shadcn/ui) for combobox, dropdown/context-menu, and popover, per the hard trigger in [ADR-012](adr/012-hand-built-tailwind-components.md#consequences) — this section's tree view, search, and per-key action menus are exactly the complex-interaction surface that ADR covers.

| Status | Task |
|--------|------|
| ⬜ | SCAN-based key listing (paginated) |
| ⬜ | Tree-view key namespace (`:` delimiter hierarchy) |
| ⬜ | Pattern matching filter (`user:*`, `session:*:data`) |
| ⬜ | Data type filter (String, Hash, List, Set, Sorted Set, Stream) |
| ⬜ | String key editor (inline edit, JSON syntax highlighting) |
| ⬜ | Hash key editor (table view, field CRUD) |
| ⬜ | List key editor (ordered view, push/pop operations) |
| ⬜ | Set key editor (member list, add/remove, membership test) |
| ⬜ | Sorted Set key editor (score sorting, range queries) |
| ⬜ | Stream key viewer (chronological messages, consumer groups) |
| ⬜ | Hash/Set/Sorted Set value pagination (`HSCAN`/`SSCAN`/`ZSCAN` cursor, see [API.md](API.md)) |
| ⬜ | List value pagination (`LRANGE` offset/limit) |
| ⬜ | String value size guard (`STRLEN` threshold + explicit fetch for oversized values) |
| ⬜ | Key creation dialog (all types) |
| ⬜ | Key deletion (single + bulk) |
| ⬜ | TTL management (set, update, remove expiry) |
| ⬜ | Key size display (`MEMORY USAGE`) |
| ⬜ | Virtual scrolling for large key sets |

### View & Filter System

| Status | Task |
|--------|------|
| ⬜ | Include/Exclude pattern rules |
| ⬜ | Saved views (persist filter combinations — requires embedded H2/R2DBC store, see [ADR-007](adr/007-embedded-persistence.md)) |
| ⬜ | Column customization (key, type, TTL, size, value preview) |
| ⬜ | Export filtered results (JSON/CSV) |

### CLI / Command Console

> Command safety model detailed in [ADR-008](adr/008-command-safety-model.md).

| Status | Task |
|--------|------|
| ⬜ | Monaco Editor integration |
| ⬜ | Redis command auto-complete |
| ⬜ | Command execution via REST API |
| ⬜ | Result formatting (JSON, Table, Raw) |
| ⬜ | Command history |
| ⬜ | Dynamic command classification via `COMMAND` introspection (write/readonly/admin flags) |
| ⬜ | Static denylist override (`SHUTDOWN`, `CONFIG SET\|REWRITE`, `CLIENT KILL\|PAUSE`, `CLUSTER FAILOVER\|RESET`, `SCRIPT FLUSH\|KILL`, `MODULE LOAD\|UNLOAD`, `REPLICAOF`/`SLAVEOF`, `ACL SETUSER\|DELUSER`, `MONITOR`, `SWAPDB`, plus `FLUSHALL`/`FLUSHDB`/`DEBUG`) |
| ⬜ | Per-instance read-only mode enforcement (shared service-layer check, also applied to Key Browser mutation endpoints) |
| ⬜ | Optional strict allowlist mode (usable with or without auth enabled) |
| ⬜ | `KEYS *` → `SCAN` conversion with warning |

### Dashboard & Monitoring

| Status | Task |
|--------|------|
| ⬜ | Redis INFO metrics collection |
| ⬜ | WebSocket real-time metrics streaming |
| ⬜ | KPI cards (total keys, memory, uptime, version) |
| ⬜ | Time-series charts (ops/sec, memory, connections) |
| ⬜ | Database selector (DB 0-15) |

### UI Shell

| Status | Task |
|--------|------|
| ✅ | App layout (Header, Sidebar, Main, StatusBar) |
| 🔵 | Sidebar navigation (instances, databases, features) |
| ✅ | Dark/Light mode toggle |
| ✅ | Breadcrumb navigation |
| ✅ | Keyboard shortcuts (Ctrl+K command palette) |
| ✅ | Toast notifications |
| ✅ | Confirmation dialogs for destructive actions |
| ✅ | Responsive layout (desktop-first) |

### E2E Testing

| Status | Task |
|--------|------|
| ⬜ | E2E smoke test: connect instance → browse keys → CRUD → CLI |
| ⬜ | E2E CI job (headless, run against Docker Compose stack) |

---

## Phase 2 — Advanced Features

> **Goal**: Deeper Redis operational capabilities for power users.
>
> **Status**: ⬜ Not Started (Post-MVP)

| Status | Feature | Description |
|--------|---------|-------------|
| ⬜ | Stream Management | Consumer group CRUD, pending messages, XACK/XCLAIM |
| ⬜ | Pub/Sub Monitor | Channel-based message listening, pattern subscribe |
| ⬜ | Slow Log Analyzer | `SLOWLOG GET` visualization, command analysis, latency charts |
| ⬜ | Memory Analysis | Key-level memory distribution (treemap), big key detection, TTL histogram |
| ⬜ | Cluster Topology | Visual node map, master/replica relationships, slot distribution |
| ⬜ | Sentinel Dashboard | Sentinel status, failover history, master monitoring |
| ⬜ | Helm Chart | Basic Kubernetes Helm chart for production deployment |

---

## Phase 3 — Enterprise & Ecosystem

> **Goal**: Enterprise-grade features and Redis ecosystem integration.
>
> **Status**: ⬜ Not Started (Post Phase 2)

| Status | Feature | Description |
|--------|---------|-------------|
| ⬜ | RedisJSON Support | Tree-view JSON editor, JSONPath query UI |
| ⬜ | RediSearch Support | Index management, query builder |
| ⬜ | RedisTimeSeries Support | Time-series charting, downsampling rules |
| ⬜ | RedisBloom Support | Bloom/Cuckoo filter configuration |
| ⬜ | Authentication (OAuth2/SSO) | GitHub, Google, Okta, Keycloak login — optional, disabled by default even after this ships (see [ADR-009](adr/009-optional-authentication.md)) |
| ⬜ | RBAC | Read-only / Admin roles, Redis ACL integration |
| ⬜ | Audit Logging | Track who modified what key |
| ⬜ | Queue Visualization | BullMQ, Celery, Sidekiq context-aware dashboards |

---

## Release Plan

| Version | Phase | Target |
|---------|-------|--------|
| 0.1.0 | Phase 1 — Infrastructure + Connection Management | TBD |
| 0.2.0 | Phase 1 — Key Browser + CLI | TBD |
| 0.3.0 | Phase 1 — Dashboard + Views (MVP Complete) | TBD |
| 0.4.0 | Phase 2 — Streams + Pub/Sub | TBD |
| 0.5.0 | Phase 2 — Memory + Slow Log + Cluster Topology | TBD |
| 1.0.0 | Phase 3 — Enterprise features | TBD |
