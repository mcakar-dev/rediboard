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

> **Goal**: A functional, deployable Redis management UI covering key browsing, CLI, and real-time monitoring.
>
> **Status**: ⬜ Not Started

### Infrastructure & Setup

| Status | Task |
|--------|------|
| ⬜ | Project scaffolding (Maven multi-module, React + Vite) |
| ⬜ | CI/CD pipeline (GitHub Actions: build, test, lint) |
| ⬜ | Docker Compose development environment |
| ⬜ | OpenAPI 3.0 spec definition |
| ⬜ | Docker image build with Jib Maven Plugin |

### Multi-Instance Connection Management

| Status | Task |
|--------|------|
| ⬜ | Redis connection configuration model (`application.yml`) |
| ⬜ | `RedisConnectionManager` — Lettuce reactive connection registry |
| ⬜ | Standalone instance support |
| ⬜ | Cluster instance support |
| ⬜ | Sentinel instance support |
| ⬜ | Connection health check (periodic ping) |
| ⬜ | TLS/SSL support |
| ⬜ | SSH Tunnel support |
| ⬜ | Instance list API + UI |

### Key Browser & Management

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
| ⬜ | Key creation dialog (all types) |
| ⬜ | Key deletion (single + bulk) |
| ⬜ | TTL management (set, update, remove expiry) |
| ⬜ | Key size display (`MEMORY USAGE`) |
| ⬜ | Virtual scrolling for large key sets |

### View & Filter System

| Status | Task |
|--------|------|
| ⬜ | Include/Exclude pattern rules |
| ⬜ | Saved views (persist filter combinations) |
| ⬜ | Column customization (key, type, TTL, size, value preview) |
| ⬜ | Export filtered results (JSON/CSV) |

### CLI / Command Console

| Status | Task |
|--------|------|
| ⬜ | Monaco Editor integration |
| ⬜ | Redis command auto-complete |
| ⬜ | Command execution via REST API |
| ⬜ | Result formatting (JSON, Table, Raw) |
| ⬜ | Command history |
| ⬜ | Dangerous command interception (FLUSHALL, FLUSHDB, DEBUG) |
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
| ⬜ | App layout (Header, Sidebar, Main, StatusBar) |
| ⬜ | Sidebar navigation (instances, databases, features) |
| ⬜ | Dark/Light mode toggle |
| ⬜ | Breadcrumb navigation |
| ⬜ | Keyboard shortcuts (Ctrl+K command palette) |
| ⬜ | Toast notifications |
| ⬜ | Confirmation dialogs for destructive actions |
| ⬜ | Responsive layout (desktop-first) |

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
| ⬜ | Authentication (OAuth2/SSO) | GitHub, Google, Okta, Keycloak login |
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
