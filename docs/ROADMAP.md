# Roadmap — RediBoard

## Status Legend

| Icon | Status |
|------|--------|
| ⬜ | Not Started |
| 🔵 | In Progress |
| ✅ | Completed |
| ⏸️ | Paused |

---

## Delivery Strategy — Vertical User Stories (INVEST)

RediBoard is built incrementally through **end-to-end vertical user stories** (`US-001` through `US-012` for Phase 1 MVP). Every user story delivers:
1. **Backend API & Domain Logic** (`rediboard-server`) with **100% JaCoCo line coverage**.
2. **Frontend UI & State Integration** (`rediboard-web`) with **100% Vitest coverage**.
3. **End-to-End Verification** so the full user flow is tested and demonstrable before moving to the next story.

### Phase 1 — Vertical User Story Backlog

| Story ID | Status | User Story (Vertical Slice) | Key Capabilities Delivered End-to-End |
|----------|--------|-----------------------------|---------------------------------------|
| **US-001** | ✅ | **Static Instance Discovery & Live Health Table** | Static `application.yml`/env config binding, `RedisConnectionManager` (lazy Lettuce connections, 5s status debounce, 5s error cooldown, bounded queue), `GET /api/instances`, and frontend `InstancesList` table (`DataTable` + `StatusBadge`). |
| **US-002** | ✅ | **Responsive UI Shell, Theme, Command Palette & Notifications** | `AppLayout` (`Header`, `Sidebar`, `Breadcrumb`, `StatusBar`), Dark/Light theme persistence (`uiStore` + `useTheme`), `CommandPalette` (`Ctrl+K`/`Cmd+K` with focus trap), `ToastContainer`, and reusable `<dialog>` `ConfirmDialog`. |
| **US-003** | ✅ | **Active Instance & Database Selector (DB 0–15) + Connection Test** | Select active Redis instance and logical database (`DB 0–15`) in UI (`instanceStore`), isolate backend connections per `(instanceId, dbIndex)` ([ADR-013](adr/013-database-scoped-connections-and-binary-safe-keys.md)), and `POST /api/instances/{id}/test` with latency feedback toast. |
| **US-004** | ✅ | **SCAN-Based Key Browser, Pattern/Type Filtering & Namespace Tree** | `GET /api/instances/{id}/databases/{db}/keys` with adaptive `SCAN` loop + pipelined `TYPE`/`PTTL`, flat list & `:` delimiter tree view, glob pattern search (`user:*`), and data-type filter. |
| **US-005** | ✅ | **String Key Viewer/Editor, TTL Management & Single/Bulk Delete** | `GET/POST/PUT/DELETE .../key?name=...` for String keys (with 1 MB size guard, 10 MB `force=true` cap, JSON formatting, UTF-8 encoding), TTL set/persist controls, single & bulk key deletion (`UNLINK`) with `ConfirmDialog`, and read-only instance guard. |
| **US-006** | ✅ | **Hash & Set Key Browsers and Editors (Cursor-Paginated)** | Cursor-paginated `HSCAN` and `SSCAN` key detail endpoints and interactive `HashEditor` (field add/edit/delete) + `SetEditor` (member add/remove) without loading entire large collections into memory. |
| **US-007** | ✅ | **List & Sorted Set Key Browsers and Editors** | Offset/limit `LRANGE` + `LPUSH`/`RPUSH`/`LSET`/`LREM` (`ListEditor`) and cursor/score-paginated `ZSCAN` + `ZADD`/`ZREM` (`SortedSetEditor`). |
| **US-008** | ✅ | **Stream Key Viewer (`XRANGE` Paginated)** | ID-range-paginated `XRANGE`/`XLEN` endpoint and chronological `StreamViewer` showing stream entry IDs and field-value pairs. |
| **US-009** | ✅ | **Interactive CLI Console & Command Safety Guard** | `POST /api/instances/{id}/databases/{db}/cli` enforcing [ADR-008](adr/008-command-safety-model.md) (static denylist, dynamic `COMMAND` write-flag check for `readOnly` instances, `KEYS` → `SCAN` warning) + frontend CLI console with command history and formatted output. |
| **US-010** | ✅ | **Dashboard KPIs & Real-Time WebSocket Metrics** | `GET /api/instances/{id}/info` + `WS /ws/instances/{id}/metrics` streaming live memory, ops/sec, connected clients, hit rate, and keyspace stats into Dashboard KPI cards and time-series charts. |
| **US-011** | ✅ | **Saved Views & Filter Presets (H2/R2DBC) + Export** | Embedded R2DBC H2 persistence ([ADR-007](adr/007-embedded-persistence.md)) for `/api/views` CRUD, sidebar/browser quick-apply of saved include/exclude patterns, and JSON/CSV export of filtered key sets. |
| **US-012** | ✅ | **Single-Container Packaging & Full Playwright E2E Suite** | Bundle `rediboard-web/dist` into `rediboard-server` static resources for single-container deployment and run automated Playwright E2E tests covering instance selection → key CRUD → CLI → dashboard. |

---

## Phase 1 — Core MVP Capability Matrix

> **Goal**: A functional, deployable Redis management UI covering key browsing, CLI, and real-time monitoring. Runs unauthenticated on `localhost`/trusted networks by default (see [ADR-009](adr/009-optional-authentication.md)).
>
> **Status**: ✅ Completed (`US-001` through `US-012` delivered — `v0.2.0` hardening + `v0.3.0` UI/UX overhaul)

### Non-Functional Targets

| Target | Threshold |
|--------|-----------|
| Key listing responsiveness | SCAN page (100 keys) returned in < 200ms against local Redis |
| Large collection browsing | Any single key's value browsable without loading more than one page (~100 fields/members) into memory at once (see [ADR-004](adr/004-scan-first-policy.md)) |
| Instance count | No hard limit; UI stays responsive with 10+ statically configured instances |
| Startup | App usable within 5s of container start (excluding Redis connection latency) |

### Infrastructure & Setup

| Status | Task | Story |
|--------|------|-------|
| ✅ | Project scaffolding (Maven multi-module, React + Vite) | US-001 |
| ✅ | CI/CD pipeline (GitHub Actions: build, test, lint) | US-001 |
| ✅ | Docker Compose development environment (loopback-bound ports) | US-001 |
| ✅ | OpenAPI spec generated at runtime via springdoc-openapi, disabled by default (`SPRINGDOC_*_ENABLED=false`) (see [ADR-010](adr/010-code-first-api.md)) | US-001 |
| ✅ | Docker image build with Jib Maven Plugin (non-root user `65532:65532`) | US-001 |
| ✅ | `rediboard-e2e` Playwright project scaffolding | US-001 |
| ✅ | Single-container frontend static asset bundling into Spring Boot jar | US-012 |

### Multi-Instance Connection Management

| Status | Task | Story |
|--------|------|-------|
| ✅ | Redis connection configuration model (`application.yml` + env vars, **static** — defined before startup) | US-001 |
| ✅ | `RedisConnectionManager` — single shared Lettuce `RedisClient` (`requestQueueSize=2048`), dead-connection eviction, shutdown guard, 5s status debounce & failed-connect cooldown | US-001 |
| ✅ | Standalone instance support | US-001 |
| ✅ | Instance list API (`GET /api/instances`) + frontend `InstancesList` table | US-001 |
| ✅ | Per-`(instanceId, database)` connection isolation & `POST /api/instances/{id}/test` | US-003 |
| ✅ | Per-instance read-only mode enforcement on Key Browser (`US-005` ✅) & CLI mutations (`US-009` ✅) ([ADR-008](adr/008-command-safety-model.md)) | US-005 / US-009 |
| ⬜ | TLS/SSL verification & custom truststore support | Phase 2 |
| ⬜ | Cluster & Sentinel instance support | Phase 2 |

### UI Shell

| Status | Task | Story |
|--------|------|-------|
| ✅ | App layout (`Header`, `Sidebar`, `Main`, `StatusBar`) | US-002 |
| ✅ | Dark/Light mode toggle persisted to `localStorage` | US-002 |
| ✅ | Breadcrumb navigation | US-002 |
| ✅ | Keyboard shortcuts (`Ctrl+K` / `Cmd+K` command palette with focus trap) | US-002 |
| ✅ | Toast notifications (`ToastContainer` with auto-dismiss & ARIA live regions) | US-002 |
| ✅ | Confirmation dialogs for destructive actions (`ConfirmDialog`) | US-002 |
| ✅ | Responsive layout (desktop-first with mobile slide-over sidebar) | US-002 |
| ✅ | Active instance & database (`DB 0–15`) selector in sidebar/header | US-003 |

### Key Browser & Management

| Status | Task | Story |
|--------|------|-------|
| ✅ | Adaptive `SCAN`-based key listing with pipelined `TYPE` + `PTTL` | US-004 |
| ✅ | Tree-view key namespace (`:` delimiter hierarchy) & pattern/type filters | US-004 |
| ✅ | String key viewer/editor (1 MB size guard, JSON formatting, TTL controls, single/bulk delete) | US-005 |
| ✅ | On-demand key size display (`MEMORY USAGE key SAMPLES 5` on key detail) | US-005 |
| ✅ | Hash & Set key editors with `HSCAN`/`SSCAN` cursor pagination | US-006 |
| ✅ | List & Sorted Set key editors with `LRANGE`/`ZSCAN` pagination | US-007 |
| ✅ | Stream key viewer with `XRANGE` pagination | US-008 |

### CLI / Command Console

| Status | Task | Story |
|--------|------|-------|
| ✅ | Command execution via REST API (`POST /api/instances/{id}/databases/{db}/cli`) | US-009 |
| ✅ | Static denylist, fail-closed container subcommand allowlist, & dynamic `COMMAND` write-flag safety model ([ADR-008](adr/008-command-safety-model.md)) | US-009 |
| ✅ | `KEYS *` → `SCAN` interception warning | US-009 |
| ✅ | Interactive CLI UI with in-memory command history & RESP3-aware formatted output | US-009 |

### Dashboard, Monitoring & Saved Views

| Status | Task | Story |
|--------|------|-------|
| ✅ | Redis `INFO` metrics endpoint & WebSocket real-time streaming | US-010 |
| ✅ | Dashboard KPI cards & time-series charts (ops/sec, memory, clients, hit rate) | US-010 |
| ✅ | Saved views CRUD (embedded H2/R2DBC offloaded to `boundedElastic`, 200-view limit, graceful degradation, [ADR-007](adr/007-embedded-persistence.md)) & client-side JSON/CSV export | US-011 |

---

## Phase 2 — Advanced Features

> **Goal**: Deeper Redis operational capabilities for power users.
>
> **Status**: ⬜ Not Started (Post-MVP)

| Status | Feature | Description |
|--------|---------|-------------|
| ⬜ | Stream Consumer Groups | Consumer group CRUD, pending messages, `XACK`/`XCLAIM` |
| ⬜ | Pub/Sub Monitor | Channel-based real-time message listening, pattern subscribe |
| ⬜ | Slow Log Analyzer | `SLOWLOG GET` visualization, command analysis, latency charts |
| ⬜ | Memory Analysis | Key-level memory distribution (treemap), big key detection, TTL histogram |
| ⬜ | Cluster & Sentinel | Cluster topology map, slot distribution, Sentinel failover monitoring |
| ⬜ | Helm Chart | Kubernetes Helm chart for production deployment |

---

## Phase 3 — Enterprise & Ecosystem

> **Goal**: Enterprise-grade features and Redis ecosystem integration.
>
> **Status**: ⬜ Not Started (Post Phase 2)

| Status | Feature | Description |
|--------|---------|-------------|
| ⬜ | Redis Stack Modules | RedisJSON, RediSearch, RedisTimeSeries, RedisBloom |
| ⬜ | Authentication (OAuth2/SSO) | Optional login (disabled by default per [ADR-009](adr/009-optional-authentication.md)) |
| ⬜ | RBAC & Audit Logging | Role-based access control and key mutation audit trail |
| ⬜ | Queue Visualization | BullMQ, Celery, Sidekiq context-aware dashboards |

---

## Release Plan

| Version | Milestone | User Stories Included |
|---------|-----------|-----------------------|
| `0.1.0` | **Phase 1 MVP Complete** (Instances, Key Browser, All 6 Editors, CLI + Kill-Switch, Live Dashboard, Saved Views, Single-Image Docker & Playwright E2E) | `US-001` – `US-012` |
| `0.1.1` | **Exact-Key Lookup & Pagination Fixes** (`SCAN` exact-key fast-path, bounded metadata concurrency, detail panel lifecycle sync) | `US-004`, `US-005` |
| `0.2.0` | **Security, Performance & Architecture Hardening** (security headers, WebSocket & CLI hardening, runtime version API/UI, virtualized tables/trees, atomic H2 limits, Clean Architecture refactor, CI/E2E smoke gates) | `US-001` – `US-012` |
| `0.3.0` | **UI/UX Overhaul & Ergonomics** (searchable instance switcher, on-demand DB 0–15 keyspace grid, collapsible sidebar, grouped command palette, redesigned Key Browser/Dashboard/CLI/Saved Views, targeted Radix UI + Lucide adoption per ADR-012) | `US-002` – `US-011` |
| `0.4.0` | Streams Consumer Groups + Pub/Sub Monitor | Phase 2 |
| `0.5.0` | Memory Analyzer + Slow Log + Cluster/Sentinel + Helm Chart | Phase 2 |
| `1.0.0` | Enterprise & Ecosystem | Phase 3 |
