# ADR-013: Database-Scoped Connections, Binary-Safe Key Routing, and Adaptive SCAN

## Status
Accepted (2026-10-18; Amended 2026-12-11 — shared `RedisClient`, `StringCodec.UTF8` reality, exact-key fast-path, and Phase 2 integrity rules)

## Context
As RediBoard transitions from the completed foundation (`US-001: Instance Listing & Health Status` and `US-002: UI Shell, Theme, Command Palette & Notifications`) into the Key Browser, CLI Console, and Monitoring user stories, four architectural design points in the initial documentation needed explicit hardening before implementation:

1. **Multi-Database Connection Scoping (`SELECT db` Concurrency Hazard):**
   `RedisConnectionManager` currently caches a single shared Lettuce connection per configured instance (`host:port/defaultDb`). However, Key Browser and CLI endpoints are scoped per logical database (`/api/instances/{instanceId}/databases/{db}/...`). Issuing `SELECT {db}` on a shared reactive connection would mutate connection state across concurrent requests from different browser tabs or users.
2. **Arbitrary & Binary Redis Key Names in URLs:**
   Redis keys frequently contain colons (`:`), slashes (`/`), percent signs (`%`), whitespace, or non-UTF-8 binary sequences. Placing key names in a URL path segment (`/keys/{key}`) causes reverse proxies, Spring WebFlux path matching, and URI decoders to reject or misroute encoded slashes (`%2F`).
3. **Production-Safe `SCAN` Pagination & Metadata Fetching:**
   A single `SCAN cursor MATCH pattern COUNT 100` command against a sparse keyspace often returns `0` keys with a non-zero cursor, forcing hundreds of HTTP round-trips if mapped 1:1 to REST calls. Furthermore, calling `TYPE`, `PTTL`, and `MEMORY USAGE` sequentially per key causes $O(3N)$ network round-trips and high CPU load on Redis.
4. **Single-Image Production Packaging:**
   `docker/docker-compose.yml` and Jib build a single `ghcr.io/mcakar-dev/rediboard` container on port `8080`, requiring a defined strategy for serving the `rediboard-web` SPA alongside the WebFlux API.

## Decision

### 1. `(instanceId, dbIndex)` Connection Scoping & Shared Client Lifecycle
`RedisConnectionManager` (backed by a single shared `RedisClient` bean in `RedisConfig` with `requestQueueSize=2048`, 2s connect timeout, and 30s command timeout) keys its connection cache by `target.connectionPoolKey()` (`host:port/database|ssl=...|user=...`, validated `0 <= database <= 15`, distinct from `identityKey()` used for instance ID slug derivation) plus a dedicated `cli:` scope for CLI commands. Each scope receives an isolated, lazily initialized Lettuce connection, checks `isOpen()` with eviction & reconnect on dead connections, and closes snapshotted connections asynchronously outside `lifecycleLock` on shutdown.

### 2. Query-Parameter Key Routing & UTF-8 Codec Reality
Single-key endpoints pass the key identifier via a query parameter (`/api/instances/{instanceId}/databases/{db}/key?name={urlEncodedKey}`) rather than a path segment (`/keys/{key}`), preventing `/` (`%2F`) misrouting.
- Currently, `LettuceRedisClientFactory` connects with `StringCodec.UTF8` (`StringKeyDetailResponse` reports `encoding: "utf8"`). Hybrid `ByteArrayCodec` + `&encoding=utf8|base64` support for arbitrary non-UTF-8 binary keys remains deferred to a future enhancement.

### 3. Adaptive `SCAN` Loop, Pipelined Metadata & Integrity Guards
- **Adaptive `SCAN` & Exact-Key Fast-Path:** `GET /api/instances/{instanceId}/databases/{db}/keys` runs an `O(k)` adaptive `SCAN` loop (`MAX_SCAN_ITERATIONS = 20`, `FILTERED_SCAN_BATCH_SIZE = 500` when filters are active, capped at `MAX_METADATA_FETCHES_PER_SCAN = 1000` per call), or a single-iteration exact-key lookup (evaluating `excludePattern` in O(1) and issuing `TYPE` + `PTTL` only) whenever `cursor=0` has no glob wildcards.
- **Bounded Concurrent `TYPE` + `PTTL`:** For keys returned in a page, `TYPE` and `PTTL` are fetched with bounded concurrency (`METADATA_CONCURRENCY = 32`).
- **On-Demand `MEMORY USAGE` & Write Integrity:** `MEMORY USAGE key SAMPLES 5` executes **only** on single-key detail requests. String reads cap `force=true` at 10 MB (`MAX_FORCED_STRING_BYTES`), Hash/Set/List/ZSet/Stream reads enforce a 4 MB adaptive page byte budget (`MAX_COLLECTION_PAGE_BYTES`) and 10 MB hard limit (`MAX_SINGLE_PAGE_HARD_BYTES`), `POST .../keys` enforces atomic `SET ... NX` (`409 KEY_ALREADY_EXISTS`), and `PUT .../key` preserves TTL with `SET ... KEEPTTL` when `ttl` is omitted.

### 4. Single-Container Static Asset Packaging & Vertical-Slice Delivery
- The production build copies `rediboard-web/dist` into `rediboard-server` classpath static resources (`static/`) with a WebFlux SPA fallback router for non-`/api` routes.
- All Phase 1 features are delivered as small, INVEST-compliant **Vertical User Stories (`US-001` – `US-012`)**, where each story spans Backend + Frontend + 100% Unit/Integration Coverage + E2E verification before the next story starts.

## Rationale
- Eliminates race conditions across concurrent multi-database requests without sacrificing Lettuce's non-blocking connection multiplexing per `(instanceId, db, ssl, username)`.
- Prevents URL path-encoding bugs on keys containing `/` (`user/123/profile`, URL caches, file paths) while keeping UTF-8 keys cleanly routable (with binary `ByteArrayCodec` + base64 deferred to Phase 2).
- Keeps key browsing fast (< 200ms per page) and safe on production Redis instances with millions of keys.
- Aligns development cadence with testable, vertical slices rather than horizontal layer-by-layer batches.

## Consequences
- **Positive:** Zero `SELECT` race conditions; full support for keys containing `/` or URL-reserved characters over UTF-8; predictable `SCAN` latency; every user story is end-to-end demonstrable and testable.
- **Negative:** Opening multiple databases on the same Redis instance creates one Lettuce connection per active `(instanceId, db)` pair (bounded by Redis's 16 logical databases).
