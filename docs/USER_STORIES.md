# RediBoard — Vertical User Stories & Delivery Plan

Every User Story in RediBoard is designed as a **Vertical Slice** following **INVEST** criteria (Independent, Negotiable, Valuable, Estimable, Small, Testable). Each story is implemented, tested at 100% unit/integration coverage on both backend and frontend, and verified end-to-end before moving to the next story.

---

## Completed Foundation Stories

### ✅ US-001: Static Instance Discovery & Live Health Table
- **As a** developer using RediBoard,
- **I want** to see all statically configured Redis instances with their live connection status (`CONNECTED` / `DISCONNECTED`), host, port, mode, and read-only badge,
- **So that** I can immediately verify which Redis instances are reachable.
- **Delivered:**
  - `RedisInstanceProperties` (`Map<String, Instance>` binding with validation and masked password logging) and domain `ConnectionTarget` decoupling
  - `RedisConnectionManager` (lazy Lettuce connections, coalesced 5s status debounce cache via `Mono.cache`, 5s failed-connection cooldown, bounded request queue `256`, `REJECT_COMMANDS` on disconnect)
  - `GET /api/instances` (`InstanceController` + `InstanceServiceImpl` with startup-sorted instance list)
  - Frontend `InstancesList` with generic `DataTable`, awaited `Refresh All` status feedback, and `StatusBadge` (Light & Dark mode)

### ✅ US-002: Responsive UI Shell, Theme, Command Palette & Notifications
- **As a** developer using RediBoard,
- **I want** a responsive application shell with Dark/Light mode, keyboard command palette (`Ctrl+K`/`Cmd+K`), breadcrumb navigation, toast notifications, and confirmation modals,
- **So that** I can navigate and operate the tool efficiently with keyboard or mouse.
- **Delivered:**
  - `AppLayout` (`Header`, `Sidebar`, `Breadcrumb`, `StatusBar`)
  - `uiStore` (Zustand) + `useTheme` hook syncing `dark` class on `<html>`
  - `CommandPalette` with keyboard navigation, state-guarded `Escape`, and focus trapping
  - `ToastContainer` (5s auto-dismiss, polite/assertive ARIA roles) and native `<dialog>` `ConfirmDialog`

### ✅ US-003: Active Instance & Database Selector (`DB 0–15`) + Connection Test
- **As a** developer managing multiple Redis environments and logical databases,
- **I want** to select an active Redis instance and switch between logical databases (`DB 0–15`) with an on-demand "Test Connection" action showing ping latency (`ms`) and Redis version,
- **So that** all subsequent Key Browser, CLI, and Dashboard views operate against my chosen instance and database without cross-tab interference.
- **Delivered:**
  - **Backend:**
    - Extended `ConnectionTarget` and `RedisConnectionManager` to support `(instanceId, dbIndex)` connection isolation (`0 <= dbIndex <= 15`) per [ADR-013](adr/013-database-scoped-connections-and-binary-safe-keys.md).
    - Implemented `POST /api/instances/{instanceId}/test` returning `{ success, latencyMs, version, mode, databases }` and `GlobalExceptionHandler` (`INSTANCE_NOT_FOUND` 404, `CONNECTION_FAILED` 503).
  - **Frontend:**
    - Created `instanceStore` (Zustand) persisting `activeInstanceId` and `activeDatabase` (`0–15`).
    - Added Instance & Database (`DB 0–15`) selector to `Header` and row-level "Test Connection" button in `InstancesList` triggering toast notifications with latency and Redis version.

### ✅ US-004: SCAN-Based Key Browser, Pattern/Type Filtering & Namespace Tree
- **As a** developer inspecting a Redis database,
- **I want** to browse keys safely via cursor-based `SCAN`, filter by glob pattern (`user:*`) and data type (`string`, `hash`, `list`, `set`, `zset`, `stream`), and toggle between a flat table and a `:` namespace tree view,
- **So that** I can explore millions of keys in < 200ms without ever blocking Redis with `KEYS *`.
- **Delivered:**
  - **Backend:**
    - `GET /api/instances/{instanceId}/databases/{db}/keys` (`KeyController`, `KeyServiceImpl`, `LettuceReactiveRedisKeyClient`, `KeyScanQuery`, `KeyScanPage`, `RedisKeySummary`, `RedisDataType`, `KeyMapper`).
    - Adaptive `SCAN` loop (`MAX_SCAN_ITERATIONS = 20`) with cross-batch key deduplication, `DBSIZE` total estimation, and reactive batched `TYPE` + `PTTL` lookup.
  - **Frontend:**
    - Activated `Key Browser` navigation in `Sidebar`, `CommandPalette`, `Breadcrumb`, and `App` (`/instances/:instanceId/databases/:db/keys` and `/keys`).
    - Built `KeyBrowser`, `KeyTreeView`, `keyColumns`, `namespaceTree`, and `useKeyScan` (`useInfiniteQuery`) with pattern filtering, data-type pills, flat/tree toggle (`:` delimiter grouping), and `"Load More"` cursor pagination.

### ✅ US-005: String Key Viewer/Editor, TTL Management & Single/Bulk Delete
- **As a** developer debugging cached payloads or session tokens,
- **I want** to view, create, edit, format (JSON/raw), set/remove TTL, and delete String keys (with a 1 MB size safety guard and read-only instance protection),
- **So that** I can inspect and manage String keys and key expirations safely.
- **Delivered:**
  - **Backend:**
    - `GET/PUT/DELETE /api/instances/{instanceId}/databases/{db}/key?name={key}`, `POST /api/instances/{instanceId}/databases/{db}/keys`, and `POST /api/instances/{instanceId}/databases/{db}/keys/bulk` (`DELETE` via `UNLINK`, `SET_TTL` via `EXPIRE`, `REMOVE_TTL` via `PERSIST`).
    - `MEMORY USAGE key SAMPLES 5` sampling, 1 MB (`1_048_576` bytes) `STRLEN` truncation guard (`?force=true` override), `KeyNotFoundException` (`404 KEY_NOT_FOUND`), and `ReadOnlyInstanceException` (`403 BLOCKED_COMMAND`) via `InstanceService.resolveWritableTarget`.
  - **Frontend:**
    - Split-pane `KeyDetailPanel` with `StringEditor` (JSON pretty-print/minify/validation, clipboard copy, size & memory usage badges, and `"Load Full Value"` truncation override), TTL update/persist controls, `CreateKeyModal` (`<dialog>`), and single + bulk delete confirmation via `ConfirmDialog`.

### ✅ US-006: Hash & Set Key Browsers and Editors (Cursor-Paginated)
- **As a** developer working with domain objects stored as Redis Hashes or Sets,
- **I want** to browse fields/members using cursor pagination (`HSCAN`/`SSCAN`) and add, edit, or remove individual fields/members,
- **So that** even hashes/sets with millions of elements can be inspected and edited without memory spikes.
- **Delivered:**
  - **Backend:**
    - Extended `GET /api/instances/{instanceId}/databases/{db}/key?name=...&cursor=0&count=100&pattern=*` using Java 17 `sealed interface` `RedisKeyDetail` / `KeyDetailResponse` and `KeyDetailReaderStrategy` (`StringKeyDetailReaderStrategy`, `HashKeyDetailReaderStrategy`, `SetKeyDetailReaderStrategy`) for Open-Closed (`OCP`) dispatch.
    - Segregated `ReactiveRedisHashClient` (`HLEN` + adaptive `HSCAN` + `HSET`/`HDEL`), `ReactiveRedisSetClient` (`SCARD` + adaptive `SSCAN` + `SADD`/`SREM`), `HashKeyController` (`PUT/DELETE /key/hash/fields`), and `SetKeyController` (`POST/DELETE /key/set/members`) with shared `RedisKeyMetadataHelper` and `ReactiveServiceExecutor`.
  - **Frontend:**
    - Built `HashEditor` (pattern filter, inline field add/edit/delete, clipboard copy, `"Load More Fields"` cursor pagination) and `SetEditor` (pattern filter, member add/remove, clipboard copy, `"Load More Members"` cursor pagination) with `useHashKeyDetail`, `useSetKeyDetail`, and `useCollectionKeyMutations`, wired into `KeyDetailPanel`.

### ✅ US-007: List & Sorted Set Key Browsers and Editors
- **As a** developer working with queues (Lists) or leaderboards/priority queues (Sorted Sets),
- **I want** to paginate List elements (`LRANGE` offset/limit) and Sorted Set members (`ZSCAN` / score order) and push/pop/update elements,
- **So that** I can inspect and manipulate ordered Redis structures end-to-end.
- **Delivered:**
  - **Backend:**
    - Extended `GET /api/instances/{instanceId}/databases/{db}/key?name=...` (`offset`/`limit` for `list`, `cursor`/`count`/`pattern` for `zset`) via `ListKeyDetailReaderStrategy` and `ZSetKeyDetailReaderStrategy` (`RedisListKeyDetail` / `ListKeyDetailResponse`, `RedisZSetKeyDetail` / `ZSetKeyDetailResponse` / `ScoredMember`).
    - Segregated `ReactiveRedisListClient` (`LLEN`, `LRANGE`, `LPUSH`/`RPUSH`, `LSET`, `LREM`), `ReactiveRedisZSetClient` (`ZCARD`, adaptive `ZSCAN`, `ZADD`, `ZREM`), `ListKeyController` (`POST/PUT/DELETE /key/list/elements`), and `ZSetKeyController` (`PUT/DELETE /key/zset/members`).
  - **Frontend:**
    - Built `ListEditor` (indexed pagination + push `HEAD`/`TAIL`, inline edit at index, remove, clipboard copy) and `SortedSetEditor` (pattern filter, member + score table, add/edit score, remove, clipboard copy, `"Load More Members"` cursor pagination) with `useListKeyDetail`, `useZSetKeyDetail`, and `useOrderedKeyMutations`, wired into `KeyDetailPanel` via `OrderedKeyEditors`.

### ✅ US-008: Stream Key Viewer (`XRANGE` Paginated)
- **As a** developer inspecting event streams,
- **I want** to browse Redis Stream entries chronologically via `XRANGE` pagination (`start`, `end`, `count`) and append/delete entries (`XADD`/`XDEL`),
- **So that** I can inspect event payloads in real time.
- **Delivered:**
  - **Backend:**
    - Extended `GET /api/instances/{instanceId}/databases/{db}/key?name=...&start=-&end=%2B&count=100` via `StreamKeyDetailReaderStrategy` (`RedisStreamKeyDetail` / `StreamKeyDetailResponse` / `StreamEntry`) using `count + 1` lookahead pagination (`hasMore`, `nextId`).
    - Segregated `ReactiveRedisStreamClient` (`XLEN`, `XRANGE`, `XADD`, `XDEL`), `StreamKeyService` / `StreamKeyServiceImpl`, and `StreamKeyController` (`POST/DELETE /key/stream/entries`).
  - **Frontend:**
    - Built `StreamViewer` (entry IDs, decoded UTC ISO timestamps, inline + expandable field-value drawer, `XADD` append form, `XDEL` delete action, clipboard copy, `"Load More Entries"` pagination) and `StreamKeyDetailSection` (`useStreamKeyDetail`, `useStreamKeyMutations`), wired into `KeyDetailPanel`.

### ✅ US-009: Interactive CLI Console & Command Safety Guard
- **As a** developer running ad-hoc Redis commands,
- **I want** an interactive CLI console that executes commands against the selected instance/database while automatically blocking dangerous commands (`FLUSHALL`, `SHUTDOWN`, `CONFIG`, `DEBUG`), intercepting `KEYS *` with a `SCAN` warning, and blocking write commands on `readOnly` instances,
- **So that** I have full CLI power with production guardrails ([ADR-008](adr/008-command-safety-model.md)).
- **Delivered:**
  - **Backend:**
    - `POST /api/instances/{instanceId}/databases/{db}/cli` (`CliController`, `CliServiceImpl`, `CliCommandSafetyGuard`, `CliCommandTokenizer`, `LettuceReactiveRedisCliClient`, `RespCliCommandOutput`, `CliSafetyProperties`).
    - Enforces static denylist (`FLUSHALL`, `SHUTDOWN`, `DEBUG`, `MONITOR`, `REPLICAOF`, `SELECT`, `MULTI`/`EXEC`, `SUBSCRIBE`, `BLPOP`/`BRPOP`, `EVAL`/`FCALL`, and destructive subcommands), optional strict allowlist (`rediboard.cli.allowlist-enabled`), dynamic `COMMAND` write-flag introspection cached per instance with baseline read-only fallback, `InstanceService.resolveWritableTarget` read-only enforcement, and explicit `acknowledgeWarning=true` confirmation gates for `KEYS` and `FLUSHDB`.
  - **Frontend:**
    - Activated `CLI Console` (`/cli` and `/instances/:instanceId/databases/:db/cli`) in `Sidebar`, `CommandPalette`, `Breadcrumb`, and `App`.
    - Built `CliConsoleView`, `CliTranscript`, `cliCatalog`, and `useExecuteCliCommand` (`useCli`) supporting structured recursive RESP output (`STRING`, `INTEGER`, `DOUBLE`, `STATUS`, `NIL`, `ERROR`, `ARRAY`), command autocomplete & syntax hints, `ArrowUp`/`ArrowDown` session command history, inline `KEYS` warning confirmation banner, and `FLUSHDB` `ConfirmDialog`.

### ✅ US-010: Dashboard KPIs & Real-Time WebSocket Metrics
- **As a** developer monitoring Redis health,
- **I want** a real-time Dashboard showing KPI cards (Used Memory, Total Keys, Connected Clients, Ops/sec, Cache Hit Rate, Uptime) and live time-series charts via WebSocket,
- **So that** I can spot memory growth, traffic spikes, or cache misses immediately.
- **Delivered:**
  - **Backend:**
    - `GET /api/instances/{instanceId}/info?section=all` (`MonitoringController`, `MonitoringServiceImpl`, `LettuceReactiveRedisMonitorClient`, `RedisInfoParser`, `MonitoringMapper`, `RedisInfoSection`, `RedisInstanceInfo`, `RedisKeyspaceStats`).
    - `WS /ws/instances/{instanceId}/metrics` (`MetricsWebSocketHandler` + `WebSocketConfig`) streaming parsed `RedisMetricsSnapshot` / `MetricsSnapshotResponse` JSON frames every 2 seconds while clients are subscribed.
  - **Frontend:**
    - Activated `Dashboard` navigation in `Sidebar`, `CommandPalette`, `Breadcrumb`, and `App` (`/dashboard` and `/instances/:instanceId/dashboard`) plus `/ws` Vite dev proxy.
    - Built `DashboardView` (6 KPI cards, server metadata header, live stream status badge), `MetricsTimeSeriesChart` (accessible SVG rolling 30-sample time-series charts for `Ops/sec` and `Memory Usage`), `KeyspaceTable` (per-database keyspace breakdown with direct links to `KeyBrowser`), and `useMonitoring` hooks (`useInstanceInfo`, `useInstanceMetricsStream`).

### ✅ US-011: Saved Views & Filter Presets (H2/R2DBC) + Export
- **As a** developer repeatedly inspecting specific key namespaces,
- **I want** to save named filter presets (instance, database, include/exclude glob patterns, data type) into embedded persistent storage and export matching keys as JSON/CSV,
- **So that** my team and I can jump to common views in one click.
- **Delivered:**
  - **Backend:**
    - Embedded R2DBC H2 schema initialization (`saved_views` table per [ADR-007](adr/007-embedded-persistence.md)), `R2dbcSavedViewRepository` (`findAll` with graceful `DataAccessException` degradation, `save`, `deleteById`), `ViewServiceImpl` (slug generation + `SavedViewNotFoundException`), and `ViewController` (`GET/POST/DELETE /api/views`).
    - Extended `GET /api/instances/{instanceId}/databases/{db}/keys` (`KeyScanQuery`, `KeyController`, `LettuceReactiveRedisKeyClient`, `GlobPatternMatcher`) with optional `excludePattern` glob filtering.
  - **Frontend:**
    - Activated `Saved Views` (`/views`) in `Sidebar`, `CommandPalette`, `Breadcrumb`, and `App` with `SavedViewsView` (default `DataTable` List View + Grid View toggle, client-side search filter, one-click `"Open in Key Browser"`, and delete confirmation).
    - Extended `KeyBrowser` and `KeyBrowserToolbar` with `excludePattern` filtering, URL search-parameter preset hydration (`pattern`, `excludePattern`, `type`), `SaveViewModal`, and JSON/CSV export (`keyExport.ts`).

---

### ✅ US-012: Single-Container Packaging & Full Playwright E2E Suite
- **As a** DevOps/developer deploying RediBoard,
- **I want** `rediboard-web` bundled directly into the `rediboard-server` container image and verified by an automated Playwright E2E suite in CI,
- **So that** `docker compose up` or `java -jar` runs the entire application on a single port (`8080`) with full regression protection across Linux/macOS/Windows (`linux/amd64`, `linux/arm64`).
- **Delivered:**
  - Single-port Spring Boot WebFlux runtime bundling `rediboard-web/dist` with `SpaWebFilter` deep-route reload fallback and non-root multi-arch `Dockerfile` (`linux/amd64`, `linux/arm64`)
  - Full Playwright E2E suite (`rediboard-e2e`) verifying instances, DB routing, SPA reloads, Key Browser + all 6 editors, CLI safety gates, live WebSocket Dashboard, Saved Views/export, and `CLI_ENABLED=false` lockdown
  - Automated CI E2E job and tag-triggered `release.yml` publishing multi-arch GHCR images + executable JAR assets (version `0.1.0`)

## Phase 1 Summary
All Phase 1 vertical slices (`US-001` – `US-012`) are completed and released in `v0.1.0`. Upcoming Phase 2 capabilities are tracked in [ROADMAP.md](ROADMAP.md).
