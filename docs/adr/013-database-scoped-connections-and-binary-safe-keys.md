# ADR-013: Database-Scoped Connections, Binary-Safe Key Routing, and Adaptive SCAN

## Status
Accepted (2026-10-18)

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

### 1. `(instanceId, dbIndex)` Connection Scoping
When database-scoped endpoints (`US-003+`) are introduced, `RedisConnectionManager` will key its connection cache by a composite `ConnectionKey(String instanceId, int database)` (validated `0 <= database <= 15` for standalone Redis). Each `(instanceId, database)` pair receives an isolated, lazily initialized Lettuce connection opened directly against that database URI—never issuing runtime `SELECT` commands on a shared connection.

### 2. Query-Parameter Key Routing & Binary-Safe Codec
Single-key endpoints will pass the key identifier via a query parameter (`/api/instances/{instanceId}/databases/{db}/key?name={urlEncodedKey}` and optional `&encoding=utf8|base64`) rather than a path segment (`/keys/{key}`).
- Internally, `ReactiveRedisKeyClient` will use `ByteArrayCodec` (or a hybrid UTF-8/Base64 wrapper) so non-UTF-8 keys and values do not throw decoding exceptions and are safely tagged with `encoding: "utf8" | "base64"`.

### 3. Adaptive `SCAN` Loop & Pipelined Metadata (`TYPE` + `PTTL` only on list)
- **Adaptive `SCAN`:** A single `GET /api/instances/{instanceId}/databases/{db}/keys` call will iterate `SCAN` reactively until either `count` matching keys are collected, `cursor == "0"` is reached, or a bounded iteration cap (`MAX_SCAN_ITERATIONS = 20`) elapses. The response returns the latest cursor so the client can resume seamlessly.
- **Pipelined `TYPE` + `PTTL`:** For keys returned in a page, `TYPE` and `PTTL` will be fetched in a single pipelined batch.
- **On-Demand `MEMORY USAGE`:** `MEMORY USAGE key SAMPLES 5` will **only** be executed on single-key detail requests (`GET .../key?name=...`), never in bulk during key list pagination.

### 4. Single-Container Static Asset Packaging & Vertical-Slice Delivery
- The production build copies `rediboard-web/dist` into `rediboard-server` classpath static resources (`static/`) with a WebFlux SPA fallback router for non-`/api` routes.
- All Phase 1 features are delivered as small, INVEST-compliant **Vertical User Stories (`US-001` – `US-012`)**, where each story spans Backend + Frontend + 100% Unit/Integration Coverage + E2E verification before the next story starts.

## Rationale
- Eliminates race conditions across concurrent multi-database requests without sacrificing Lettuce's non-blocking connection multiplexing per `(instanceId, db)`.
- Prevents URL path-encoding bugs on keys containing `/` (`user/123/profile`, URL caches, file paths) and guarantees binary key safety.
- Keeps key browsing fast (< 200ms per page) and safe on production Redis instances with millions of keys.
- Aligns development cadence with testable, vertical slices rather than horizontal layer-by-layer batches.

## Consequences
- **Positive:** Zero `SELECT` race conditions; full support for keys containing `/` or binary bytes; predictable `SCAN` latency; every user story is end-to-end demonstrable and testable.
- **Negative:** Opening multiple databases on the same Redis instance creates one Lettuce connection per active `(instanceId, db)` pair (bounded by Redis's 16 logical databases).
