# ADR-007: Embedded Persistence for Saved Views (H2/R2DBC)

## Status
Accepted (Amended 2026-12-11 — reflects implemented `saved_views`-only scope, `boundedElastic` offloading, lazy `schema.sql` init, and 200-view limit)

## Context
Redis instance definitions remain **static config** (`application.yml` + env vars, defined before startup — no runtime "add instance" UI). That decision removes the need for a datastore to manage instances.

However, Phase 1 also plans **saved views / filters / favorites** (persisted filter combinations, pinned keys), which must survive container restarts. No datastore was previously defined anywhere in the tech stack.

Two embedded options were considered:
1. **SQLite** — familiar file format, wide external tooling (`sqlite3` CLI), but Java's reactive (R2DBC) SQLite drivers are immature/unmaintained; using SQLite would force a blocking JDBC bridge, undermining the non-blocking architecture (ADR-003).
2. **H2** — embedded, file-mode, and has a mature, actively maintained `r2dbc-h2` driver that integrates natively with Spring WebFlux.

## Decision
Use **H2** in embedded file mode, accessed via **R2DBC** (`io.r2dbc:r2dbc-h2`), exclusively for **Saved Views** (`saved_views` table in `classpath:schema.sql`):
- Saved views / filter combinations (`MAX_SAVED_VIEWS = 200` enforced atomically in SQL via `saveIfUnderLimit` with a 5s storage timeout, comma characters rejected inside column names)

UI theme/instance preferences live in browser `localStorage`, CLI command history is strictly **in-memory** (never persisted to H2 or `sessionStorage`), and Redis instance definitions/credentials remain in static configuration.

## Rationale
- **R2DBC + `boundedElastic` offload**: Because file-mode H2 performs blocking filesystem I/O inside `r2dbc-h2`, all `R2dbcSavedViewRepository` operations are explicitly offloaded to `Schedulers.boundedElastic()` so Netty event-loop threads are never blocked
- **Zero ops burden**: a single file inside the container volume (`/app/data/rediboard.mv.db`) — no external DB process, matching the project's "lightweight, no bloat" positioning
- **Simple idempotent schema**: 1 table (`saved_views`), initialized lazily via cached `schemaInitMono` running `CREATE TABLE IF NOT EXISTS` from `classpath:schema.sql` rather than Flyway
- **Optional by nature**: this store only holds convenience/UI state, never core functionality

## Consequences
- Dependencies: `io.r2dbc:r2dbc-h2`, `com.h2database:h2`
- No Flyway dependency required for single-table `schema.sql` initialization (can be revisited if multi-table migrations become necessary)
- The H2 file is persisted in `/app/data` (`docker-compose.yml` volume mapping, documented in [DOCKER.md](../DOCKER.md))
- Graceful degradation (implemented): `findAll()` catches `DataAccessException` and `TimeoutException` and degrades cleanly to an empty list (`[]`) if `/app/data` is unwritable or slow, allowing the app to boot and serve Redis browsing while saved-view writes/deletes fail clearly
