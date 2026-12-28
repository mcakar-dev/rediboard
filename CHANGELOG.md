# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

_No unreleased changes yet._

## [0.3.0] - 2026-12-29

### Added
- **Instance & Database Selection**: Added searchable `InstanceSwitcher` header popover (with live status dots, mode, and read-only badge) and `DatabaseSwitcher` 4×4 `DB 0–15` grid with on-demand keyspace counts and explicit accessible labels
- **Navigation & Shell Polish**: Added collapsible icon-rail desktop `Sidebar` (`localStorage`-persisted) and grouped `CommandPalette` (`Navigation`, `Instances`, `Databases`, `Preferences`)
- **Key Browser, Saved Views & Branding**: Added Radix `Export` dropdown (`Export JSON` / `Export CSV`), toggleable `Exclude` filter, `Select all visible keys` header checkbox, clickable view names in Saved Views (List & Grid), custom RediBoard SVG logo (`docs/assets/logo.svg`, `favicon.svg`), and dark-mode README screenshots (`docs/assets/screenshots/*.png`)
- **Dev Proxy Configuration**: Added configurable `VITE_API_PROXY_TARGET` and `VITE_WS_PROXY_TARGET` environment overrides in `rediboard-web/vite.config.ts`

### Changed
- **UI Primitives & Icons**: Adopted targeted MIT/ISC primitives (`@radix-ui/react-popover`, `@radix-ui/react-dropdown-menu`, and `lucide-react`) documented in the ADR-012 amendment (`docs/adr/012-hand-built-tailwind-components.md`)
- **Redesigned Screens**: Refreshed `Header`, `Sidebar`, `Breadcrumb`, `StatusBar`, `InstancesList` (active row badge, quick Keys/Dashboard/CLI actions, inline latency), `DashboardView` (memory progress bar, crosshair hover tooltip, quick links), `CliWorkspace` (terminal-contrast transcript, unified focus ring, inline shortcut placeholder), `DataTable`, `StreamViewer`, and `SavedViewsView`
- **E2E Selectors**: Updated `rediboard-e2e` Playwright tests (`instances.spec.ts`, `dashboard-views.spec.ts`) for the new popover and dropdown UI

### Fixed
- Fixed `DatabaseSwitcher` missing key counts on read-only/replica instances by sharing the React Query cache key and fetching `INFO` on demand
- Fixed light-mode native form control and scrollbar theming (`color-scheme: light` with `:root.dark { color-scheme: dark }`)
- Fixed `ToastContainer` overlapping `StatusBar`, mobile (`390×844`) header/drawer clipping, focus-ring clipping (`outline-offset: -1px`), and table cell wrapping across Instances, Key Browser, Dashboard Keyspace, and Saved Views

## [0.2.0] - 2026-12-13

### Security
- **Security Headers & WebSocket Hardening**:
  - Added `SecurityHeadersWebFilter` emitting `Content-Security-Policy` (`frame-ancestors 'none'`), `X-Content-Type-Options: nosniff`, and `Referrer-Policy: no-referrer`
  - Disabled Springdoc/Swagger UI endpoints by default (`SPRINGDOC_API_DOCS_ENABLED=false`, `SPRINGDOC_SWAGGER_UI_ENABLED=false`)
  - Bound `docker/docker-compose.standalone.yml` ports to loopback (`127.0.0.1`) by default
  - Restricted WebSocket metrics handshake to `GET` with wildcard CORS rejection, plus `Semaphore` session limits (`MONITORING_MAX_WS_SESSIONS`, default `100`, closing overflow with `1013`) and `Mono.defer` cleanup
- **CLI Safety & Data Protection**:
  - Added `ALLOWED_CONTAINER_SUBCOMMANDS` fail-closed allowlist (including `SENTINEL` and container command checks), `MEMORY PURGE` / repeated `COUNT` / dangerous command guards, and moved CLI command history to in-memory-only frontend state
  - Enabled `@Valid` request validation, CSV injection neutralization in `keyExport`, comma rejection in column names, `ErrorBoundary` fallback UI, and `GlobalExceptionHandler` catch-all sanitization (external-origin `IllegalArgumentException` and `Exception` messages redacted)

### Added
- **Runtime Application Version (`BuildProperties` -> `/api/config` -> `StatusBar`)**:
  - Added `spring-boot-maven-plugin` `build-info` generation (`BuildProperties`) as the single runtime version source for both `OpenApiConfig` and `GET /api/config` (`version`)
  - Updated `StatusBar` to display `vX.Y.Z · GitHub · Issues` with safe external links (`target="_blank" rel="noopener noreferrer"`) and no background outbound update checks
- **Release & CI Verification Hardening**:
  - Added `HEALTHCHECK`, pinned base image tags, and non-root `/app/data` Jib permissions
  - Extended CI and release workflows with Docker Buildx runtime smoke tests, shell script unit/Static checks (`test_seed-redis.sh` / `shellcheck`), `REDISCLI_AUTH` seed propagation, pre-release `:latest` protection, and Playwright `rediboard-e2e` execution (full + CLI-disabled)

### Performance
- **Shared Reactive Redis Client & Non-Blocking Persistence**:
  - Switched `RedisConnectionManager` to a single shared Lettuce `RedisClient` (`requestQueueSize=2048`) with dead-connection eviction and shutdown race guards
  - Eliminated $O(k^2)$ intermediate copies in Key/Hash/Set/ZSet scans, bounded filtered scan batches (`FILTERED_SCAN_BATCH_SIZE = 500`, `MAX_METADATA_FETCHES_PER_SCAN = 1000`), and enforced 4 MB (`MAX_COLLECTION_PAGE_BYTES`) / 10 MB (`MAX_SINGLE_PAGE_HARD_BYTES`) collection/stream page budgets
  - Replaced non-atomic saved-view limit checks with atomic H2 `saveIfUnderLimit` (`MAX_SAVED_VIEWS = 200`), `boundedElastic` R2DBC offloading, and 5s storage timeout
- **Frontend Virtualization & Cache Efficiency**:
  - Added shared `useVirtualWindow` hook (`requestAnimationFrame` scroll coalescing + `ResizeObserver`) powering `DataTable` and `KeyTreeView` (`TREE_VIRTUALIZATION_THRESHOLD = 100`)
  - Patched TTL in-place via React Query cache (`setQueriesData`) instead of re-invalidating infinite key scans, added `React.memo` row rendering + `10_000`-char string truncation in `CliTranscript`, and enabled `React.lazy` route splitting

### Changed
- **Key Mutation Semantics & Glob Matching**:
  - Enforced atomic `SET NX` on `POST .../keys` returning `409 KEY_ALREADY_EXISTS`, preserved TTL via `KEEPTTL` on `PUT .../key`, and applied 10 MB OOM cap on `force=true` reads
  - Updated `GlobPatternMatcher` to iterative non-backtracking $O(N \cdot M)$ matching supporting `[abc]`, `[a-z]`, `[^a]`, and `\` escapes
- **Architecture & Hook Refactoring**:
  - Extracted `ReactiveRedisInstanceClient` (DIP), moved shared CLI constants out of `service` to fix `client -> service` package inversion, eliminated circular imports (`SavedViewsGrid` / `savedViewColumns`), moved shared formatters to `src/lib/`, and unified shared hooks (`useClipboardCopy`, `useExpandableSet`, `useResolvedInstanceRoute`)

### Fixed
- Fixed RESP3 `set(boolean)` and `setBigNumber` handling, List/Stream `RedisCommandExecutionException` error mapping, and offset overflow protection
- Fixed graceful `findAll()` degradation on R2DBC `DataAccessException` and `TimeoutException` ([ADR-007](docs/adr/007-embedded-persistence.md))
- Fixed frontend `Header` instance/database sync across all routes, route-sync back-navigation, `404` vs inline `Retry` (`KeyDetailErrorAlert`) in key editors, `apiRequest` JSON parse error handling, `useMonitoring` WebSocket constructor/payload guards with exponential backoff, and modal backdrop clicks

## [0.1.1] - 2026-11-17

### Fixed
- **Direct exact-key lookup & partial-scan pagination (`LettuceReactiveRedisKeyClient`, `GlobPatternMatcher`, `KeyBrowser`)**:
  - Added an exact-key lookup fast-path (`TYPE` + `PTTL`) when scanning from cursor `0` with a literal key pattern (no Redis glob metacharacters `*`, `?`, `[`, `]`, `\`), fixing missed exact keys on large databases where `SCAN` stops at `MAX_SCAN_ITERATIONS`
  - Bounded `flatMapSequential` concurrency (`METADATA_CONCURRENCY = 32`) in key metadata and bulk TTL/persist operations to prevent `RedisException: Internal stack size exceeded: 256` on type-filtered or dense key scans, and expanded `SCAN COUNT` on filtered scans only after iteration 0
  - Kept the `Load More` action visible in `KeyBrowserListPanel` when an intermediate scan batch returns `0` matches with `hasMore: true`
- **Key Browser detail panel lifecycle & split-grid layout (`KeyBrowser`, `useKeyDetailSelection`)**:
  - Automatically closes `KeyDetailPanel` when the inspected key leaves the visible `keys` list (on filter change, type switch, refresh, or deletion) and prevents closed panels from phantom-reopening on subsequent loads
  - Keeps `Key list panel` rendered as the first grid column even when empty/loading/error so `KeyDetailPanel` always remains anchored in the right column

## [0.1.0] - 2026-11-15

### Added
- **US-012 Single-Container Packaging & Playwright E2E Suite (`rediboard-e2e`)**:
  - End-to-end Playwright specs running against the single-container Spring Boot + bundled React runtime (`http://localhost:8080`): instance list & connection latency test, DB `0–15` selector & SPA deep-route reload fallback, Key Browser & all 6 data type editors (String, Hash, Set, List, Sorted Set, Stream) + TTL + bulk delete, CLI Console execution/history/`FLUSHALL` block/`KEYS` warning/`FLUSHDB` confirmation, live WebSocket Dashboard metrics/charts, and Saved Views + JSON/CSV export + Command Palette + Theme toggle
  - Dedicated `playwright.cli-disabled.config.ts` verification ensuring `CLI_ENABLED=false` hides CLI UI affordances, blocks `/cli` route, and returns HTTP `403 CLI_DISABLED`
- **Configurable CLI Kill-Switch (`CLI_ENABLED`)**: added `CLI_ENABLED` (`true` by default) configuration across Spring Boot (`rediboard.cli.enabled`), `/api/config`, `docker-compose.yml`, `docker-compose.standalone.yml`, `.env.standalone.example`, and frontend guards
- **Release & Open-Source Packaging**:
  - Added root MIT [LICENSE](LICENSE) (`0.1.0` versions synced across Maven POMs and npm packages)
  - Added dedicated [docs/DOCKER.md](docs/DOCKER.md) covering `docker run` / Compose usage, Redis topologies, `/app/data` non-root permissions (`65532:65532`), complete environment variables, and reverse-proxy hardening
  - Multi-arch `.github/workflows/release.yml` publishing `linux/amd64` + `linux/arm64` Docker images to GHCR (`v0.1.0`, `0.1`, `latest`), executable `rediboard-server-0.1.0.jar` + SHA-256 checksum assets, and curated GitHub Release notes
  - Added `--platform=$BUILDPLATFORM` to Docker build stages for fast cross-architecture builds
- Project documentation structure (README, Architecture, Roadmap, API Reference, Development Guide, ADRs)
- Implementation plan and technology decisions
- ADR-007: Embedded persistence for saved views (H2/R2DBC)
- ADR-008: Command safety model (denylist, per-instance read-only mode, optional allowlist)
- ADR-009: Optional, disabled-by-default authentication
- Security notice in README (unauthenticated-by-default, localhost/trusted-network usage)
- Big-key pagination design for the Key Value API (Hash/Set/ZSet SCAN cursors, List offset/limit, String size guard)
- `rediboard-server` scaffold: Spring Boot 3 WebFlux backend (Java 17, package `io.github.mcakardev.rediboard`)
- `rediboard-web` scaffold: Vite + React 19 + TypeScript + Tailwind v4 frontend
- Static Redis instance configuration binding (`RedisInstanceProperties`, `application.yml`/env vars)
- `RedisConnectionManager` — lazy, cached Lettuce reactive connections per instance (standalone only)
- `GET /api/instances` — lists configured instances with live connection status (id, name, host, port, status, mode, readOnly)
- Frontend instances feature: `useInstances` hook (TanStack Query) + `InstancesList` component, wired into `App.tsx`
- Real instances table (`components/data-table/DataTable`, generic over TanStack Table v9's `useTable`) with a `StatusBadge` component (`components/common/`) and typed `instanceColumns` (name, host, port, mode, read-only, status), replacing the bare name/status list
- Backend unit + Testcontainers tests with JaCoCo enforcing 100% line coverage
- Frontend unit tests (Vitest + React Testing Library) with 100% coverage (statements/branches/functions/lines)
- `docker/docker-compose.dev.yml` (Redis only) and `docker/docker-compose.yml` (full stack)
- GitHub Actions CI (`.github/workflows/ci.yml`) — backend `mvn verify`, frontend lint/test/build
- `rediboard-e2e` Playwright scaffold with a smoke test
- UI Shell: `react-router-dom` routing (`/instances` as the initial real route), `AppLayout` composing `Header`, `Sidebar`, `Breadcrumb`, and `StatusBar`
- `Header` with app title, mobile sidebar toggle, and a dark/light theme toggle button
- `Sidebar` with a real navigation link to Instances and disabled placeholders for not-yet-implemented sections (Key Browser, CLI Console, Dashboard, Saved Views)
- `StatusBar` showing the live configured-instance count via `useInstances`
- `Breadcrumb` derived from the current route
- Tailwind v4 class-based dark mode (`@custom-variant dark`) driven by a Zustand `uiStore` (`theme`, `sidebarOpen`, `toasts`) persisted to `localStorage`, and a `useTheme` hook toggling the `dark` class on `<html>`
- `ToastContainer` rendering dismissible toast notifications from `uiStore`
- `ConfirmDialog`, a reusable native `<dialog>`-based confirmation modal for destructive actions
- `CommandPalette` (Ctrl+K / Cmd+K) with a small set of functional commands (navigate to Instances, toggle theme)
- Redis ACL username support in configuration (`RedisInstanceProperties`, `RedisUriFactory`, `application.yml`, `DEVELOPMENT.md`)
- US-003: Database-scoped connection isolation (`0 <= database <= 15`) via `ConnectionTarget.withDatabase` and `RedisConnectionManager.getConnection(ConnectionTarget, int)` per ADR-013
- US-003: `POST /api/instances/{instanceId}/test` endpoint (`InstanceController`, `InstanceServiceImpl`, `ConnectionTestResult`, `ConnectionTestResponse`) returning ping latency (`ms`), Redis version, mode, and logical database count
- US-003: Domain exception hierarchy (`RediBoardException`, `InstanceNotFoundException` 404, `ConnectionException` 503, `ErrorCode`, `ErrorResponse`) and `@RestControllerAdvice` `GlobalExceptionHandler`
- US-003: Frontend `useInstanceStore` (Zustand) persisting `activeInstanceId` and `activeDatabase` (`DB 0–15`) to `localStorage`, integrated into `Header` selectors and row-level `Test Connection` actions in `InstancesList`
- US-004: `GET /api/instances/{instanceId}/databases/{db}/keys` endpoint (`KeyController`, `KeyServiceImpl`, `LettuceReactiveRedisKeyClient`, `KeyScanQuery`, `KeyScanPage`, `RedisKeySummary`, `RedisDataType`, `KeyMapper`) with adaptive `SCAN` iteration (`MAX_SCAN_ITERATIONS = 20`), cross-batch key deduplication, `DBSIZE` total estimation, and reactive batched `TYPE` + `PTTL` resolution
- US-004: Frontend `KeyBrowser`, `KeyTreeView`, `keyColumns`, `namespaceTree`, and `useKeyScan` (`useInfiniteQuery`) supporting glob pattern search, data-type filter pills, Flat/Tree view toggle (`:` namespace grouping), and cursor-paginated `"Load More"`, wired into `Sidebar`, `CommandPalette`, `Breadcrumb`, and `App` routes (`/instances/:instanceId/databases/:db/keys` and `/keys`)
- US-005: Backend String key CRUD (`GET/PUT/DELETE /api/instances/{instanceId}/databases/{db}/key`, `POST /api/instances/{instanceId}/databases/{db}/keys`) and bulk key operations (`POST /api/instances/{instanceId}/databases/{db}/keys/bulk` supporting `DELETE` via `UNLINK`, `SET_TTL` via `EXPIRE`, and `REMOVE_TTL` via `PERSIST`), with `MEMORY USAGE key SAMPLES 5`, 1 MB (`1_048_576` bytes) `STRLEN` truncation guard (`?force=true`), `KeyNotFoundException` (`404 KEY_NOT_FOUND`), and `ReadOnlyInstanceException` (`403 BLOCKED_COMMAND`)
- US-005: Frontend `KeyDetailPanel`, `StringEditor` (JSON pretty-print/minify/validation, clipboard copy, size & memory usage badges, `"Load Full Value"` truncation override), TTL update/persist controls, `CreateKeyModal` (`<dialog>`), and single/bulk key deletion with `ConfirmDialog`
- US-006: Backend cursor-paginated `Hash` and `Set` key detail reading (`GET /api/instances/{instanceId}/databases/{db}/key?name=...&cursor=0&count=100&pattern=*`) via Java 17 `sealed interface` `RedisKeyDetail` / `KeyDetailResponse` and `KeyDetailReaderStrategy` (`String`, `Hash`, `Set`), plus dedicated `HashKeyController` (`PUT/DELETE /key/hash/fields` for `HSET`/`HDEL`) and `SetKeyController` (`POST/DELETE /key/set/members` for `SADD`/`SREM`)
- US-006: Frontend `HashEditor` (pattern search, inline field add/edit/delete, clipboard copy, cursor pagination) and `SetEditor` (pattern search, member add/remove, clipboard copy, cursor pagination) with `useHashKeyDetail`, `useSetKeyDetail`, and `useCollectionKeyMutations`
- US-007: Backend offset/limit-paginated `List` (`LRANGE`/`LLEN`) and cursor-paginated `Sorted Set` (`ZSCAN`/`ZCARD`) key detail reading via `ListKeyDetailReaderStrategy` and `ZSetKeyDetailReaderStrategy` (`RedisListKeyDetail` / `ListKeyDetailResponse`, `RedisZSetKeyDetail` / `ZSetKeyDetailResponse` / `ScoredMember`), plus dedicated `ListKeyController` (`POST/PUT/DELETE /key/list/elements` for `LPUSH`/`RPUSH`/`LSET`/`LREM`) and `ZSetKeyController` (`PUT/DELETE /key/zset/members` for `ZADD`/`ZREM`)
- US-007: Frontend `ListEditor` (indexed pagination + push `HEAD`/`TAIL`, inline edit at index, remove, clipboard copy) and `SortedSetEditor` (pattern search, member + score table, add/edit score, remove, clipboard copy, cursor pagination) with `useListKeyDetail`, `useZSetKeyDetail`, `useOrderedKeyMutations`, and `OrderedKeyEditors`
- US-008: Backend ID-range-paginated `Stream` (`XRANGE`/`XLEN`) key detail reading via `StreamKeyDetailReaderStrategy` (`RedisStreamKeyDetail` / `StreamKeyDetailResponse` / `StreamEntry`) with `count + 1` lookahead pagination (`hasMore`, `nextId`), plus dedicated `StreamKeyController` (`POST/DELETE /key/stream/entries` for `XADD`/`XDEL`)
- US-008: Frontend `StreamViewer` (entry IDs, decoded UTC ISO timestamps, expandable field-value drawer, `XADD` append form, `XDEL` delete action, clipboard copy, range & cursor pagination) with `useStreamKeyDetail`, `useStreamKeyMutations`, and `StreamKeyEditor`
- US-010: Backend Redis `INFO` metrics endpoint (`GET /api/instances/{instanceId}/info?section=all`) and real-time WebSocket metrics stream (`WS /ws/instances/{instanceId}/metrics`) via `MonitoringController`, `MonitoringServiceImpl`, `LettuceReactiveRedisMonitorClient`, `RedisInfoParser`, `MetricsWebSocketHandler`, and `WebSocketConfig`
- US-010: Frontend `DashboardView` (`/dashboard` and `/instances/:instanceId/dashboard`) with 6 KPI cards, accessible SVG time-series charts (`MetricsTimeSeriesChart`), per-database `KeyspaceTable`, and `useMonitoring` hooks
- US-011: Backend embedded R2DBC H2 persistence (`schema.sql`, `R2dbcSavedViewRepository`, `ViewServiceImpl`, `ViewController`) for `GET/POST/DELETE /api/views` and deterministic non-backtracking `excludePattern` glob filtering (`GlobPatternMatcher`, `KeyScanQuery`, `LettuceReactiveRedisKeyClient`)
- US-011: Frontend `SavedViewsView` (`/views` with default `DataTable` List View, Grid View toggle, and client-side search filter), `SaveViewModal`, URL preset hydration in `KeyBrowser`, and formula-safe CSV/JSON key export (`keyExport.ts`)
- US-009: Backend interactive CLI endpoint (`POST /api/instances/{instanceId}/databases/{db}/cli`) with `CliCommandTokenizer`, `CliCommandSafetyGuard` (static denylist, subcommand denylist, optional strict allowlist, dynamic `COMMAND` write-flag introspection with baseline fallback, `KEYS`/`FLUSHDB` acknowledgment gates), `LettuceReactiveRedisCliClient`, and recursive `RespCliCommandOutput`
- US-009: Frontend `CliConsoleView` (`/cli` and `/instances/:instanceId/databases/:db/cli`), `CliTranscript`, `cliCatalog`, and `useExecuteCliCommand` supporting structured RESP rendering, command autocomplete, `ArrowUp`/`ArrowDown` session history, `KEYS` warning banner, and `FLUSHDB` confirmation dialog

### Changed
- Upgraded Spring Boot 3.3.4 → 3.5.16 and springdoc-openapi 2.6.0 → 2.8.17; the backend now depends on `lettuce-core` directly instead of `spring-boot-starter-data-redis-reactive`
- API approach switched from contract-first codegen to hand-written WebFlux controllers with the OpenAPI spec generated at runtime via springdoc-openapi (ADR-010, supersedes ADR-005)
- Public instance `id` generation uses `SlugUtils.slugify(host + ":" + port + "/" + database)`, explicitly omitting authentication credentials and usernames to prevent credential leakage (Issue N6)
- Added server-side status debouncing with 5s cache TTL in `RedisConnectionManager` to mitigate concurrent polling load (Issue N11)
- Restricted CORS mappings in `CorsConfig` to local dev origins (`http://localhost:5173`, `http://127.0.0.1:5173`) and `GET`/`POST`/`PUT`/`DELETE` requests (Issue N4, updated in US-003 and US-005)
- `RedisInstance.id` (and `GET /api/instances` response `id`) now derived from the instance's `host:port/database` instead of its display name, so two instances configured with the same display name no longer collide on the same id or the same cached connection
- `InstanceServiceImpl.listInstances()` uses `flatMapSequential` instead of `flatMap` so the instance list order is stable across requests instead of shuffling with ping latency
- `RedisInstanceProperties.Instance.toString()` masks the password field (`<redacted>`/`<empty>`) instead of exposing it in logs
- `SlugUtils.slugify` falls back to a default slug (`"instance"`) for `null`/blank input instead of throwing or returning an empty string
- `LettuceRedisClientFactory`'s blocking connect now runs on `Schedulers.boundedElastic()` instead of the WebFlux event-loop thread, with bounded request queue (`256`) and `REJECT_COMMANDS` disconnected behavior
- Failed Redis connection attempts are now cached for a 5s cooldown (`RedisConnectionManager`) instead of retrying a blocking connect on every request while an instance is down; replaced connections in `registerConnection` are defensively closed and status probe failures are logged via SLF4J
- `RedisConnectionManager.shutdown()` now closes the underlying `RedisClient` (not just the connection) via a new `LettuceConnection` wrapper, and logs (rather than silently swallows) any error encountered while closing
- `RedisInstanceProperties.instances` changed from `List<Instance>` to `Map<String, Instance>` (keyed by index string, e.g. `"0"`) — fixes a real bug where Spring Boot doesn't merge `@ConfigurationProperties` List/array bindings across property sources: overriding just `REDIS_INSTANCES_0_HOST`/`_PORT` via env vars silently nulled out `name` and reset other fields to Java defaults instead of falling back to the `application.yml` defaults, because env vars are a separate, higher-precedence source than the YAML file. Maps merge correctly across sources, so this now works as documented. All existing `REDIS_INSTANCES_n_*` env var names are unchanged (see [ADR-011](docs/adr/011-map-based-instance-config-binding.md))
- Added `OpenApiConfig` bean so the springdoc-generated spec has a proper title/description/version instead of the generic `"OpenAPI definition"`/`"v0"` defaults, and added `SPRINGDOC_API_DOCS_ENABLED`/`SPRINGDOC_SWAGGER_UI_ENABLED` environment toggles
- `InstanceServiceImpl.listInstances()` materializes to a `List` before building its `Flux` (was `Flux.fromStream(Stream)`, a non-repeatable-subscription anti-pattern) and breaks ties between non-numeric instance keys alphabetically instead of relying on incidental `Map` iteration order
- Bound `docker/docker-compose.dev.yml` (`127.0.0.1:6379:6379`) and `docker/docker-compose.yml` (`127.0.0.1:8080:8080`) ports to loopback and configured Jib container image to run as non-root user (`65532:65532`)
- Memoized `CommandPalette` command list and filtered items with `useMemo` and added dark-mode badge contrast variants to `StatusBadge`
- Standardized all backend and frontend unit/integration tests to strict `given_when_then` camelCase naming, constructor injection, and `@MockitoBean`

### Fixed
- `index.css` gives `body` actual light/dark background and text colors (`bg-white`/`dark:bg-neutral-900`, etc.) — previously the `.dark` class toggled correctly but nothing in the app actually set a background/text color, so the dark/light theme toggle was visibly a no-op
- `Sidebar` is now a fixed overlay with a backdrop and slide-in transition on mobile instead of an in-flow flex child, which used to squish `<main>` down to a sliver of its viewport width when opened on narrow screens; it also now closes itself when a nav link is clicked
- `Breadcrumb`'s "Home" and ancestor segments are real `react-router-dom` `Link`s (with `aria-current="page"` on the active segment) instead of inert text
- `StatusBar` now distinguishes loading/error/zero states instead of showing a false "0 instances configured" while the request is still in flight or has failed
- `ToastContainer` toasts now auto-dismiss after 5s and use `role="alert"`/`aria-live="assertive"` for the `error` variant instead of persisting indefinitely with a passive `polite` live region
- `CommandPalette` supports `ArrowUp`/`ArrowDown`/`Enter` keyboard navigation, exposes `aria-modal`/`role="listbox"`/`role="option"`, and restores focus to the previously-focused element on close
- `Header`'s mobile sidebar toggle button now exposes `aria-expanded`/`aria-controls`
- `ConfirmDialog` now links its title/message via `aria-labelledby`/`aria-describedby` and closes when the backdrop is clicked
- `useUiStore`'s `localStorage` access is now wrapped in try/catch so a blocked/sandboxed storage API can't crash the app at module load
- `AppLayout`'s `<main>` now has `min-w-0` so the flex layout can shrink below the intrinsic width of wide children (e.g. the instances table) instead of overflowing the viewport horizontally
- `CommandPalette` now traps `Tab`/`Shift+Tab` focus between the search input and the last visible command instead of letting focus escape into the obscured background
- `ToastContainer` falls back to the `info` style for an unmapped toast variant and hides the dismiss `×` glyph from assistive tech
- `useTheme()`'s DOM-sync effect now runs once at the `App` root instead of redundantly in both `Header` and `CommandPalette`
- `Header` is now a positioned, opaque, higher-stacked element (`relative z-50 bg-white dark:bg-neutral-900`) so the mobile `Sidebar` overlay (`z-40`) no longer visually and functionally covers the header's sidebar-toggle button while open
- Coalesced concurrent status checks per instance using reactive `Mono.cache(Duration)` (`STATUS_CACHE_TTL`) in `RedisConnectionManager`, decoupled the `client` package from `config.RedisInstanceProperties` via `model.domain.ConnectionTarget`, added `RedisCommandTimeoutException` handling, pre-sorted `InstanceServiceImpl` instances at `@PostConstruct` startup, and made CORS allowed origins configurable via `rediboard.cors.allowed-origins`
- Scoped `QueryClient` instantiation in `App.tsx`, awaited `refetch()` before dispatching refresh toast feedback in `InstancesList.tsx`, guarded `CommandPalette.tsx` Escape key handler when closed, and extracted error message parsing in `client.ts`

### Removed
- Hand-written OpenAPI spec file (`rediboard-api.yaml`) — redundant with `docs/API.md` and the springdoc-generated runtime spec

### Docs
- ADR-012: Hand-built Tailwind CSS components instead of a component library, supersedes ADR-006's Shadcn/ui choice — the UI Shell was actually built with plain Tailwind + native HTML elements, no Shadcn/ui or Radix UI dependency was ever added
- Corrected `README.md`/`docs/ARCHITECTURE.md`/ADR-002 to stop referencing Shadcn/ui and to say React 19 (was React 18+), and aligned `README.md` Docker port mappings (`127.0.0.1:8080:8080`, `127.0.0.1:6379:6379`) and TypeScript 6.0 badge
- Moved `stories_RB-001.md` out of `.gitignore`d `ai/` into tracked `docs/USER_STORIES.md` and linked across project documentation
- `rediboard-web/README.md` replaced the default Vite template content with a real project-specific quick reference

### Infrastructure
- CI/CD workflows (`.github/workflows/ci.yml` and `.github/workflows/release.yml`) validating backend, frontend, single-container Playwright E2E, and multi-arch release artifacts; Phase 2 backlog items are tracked in [docs/ROADMAP.md](docs/ROADMAP.md)
