# ADR-007: Embedded Persistence for Saved Views (H2/R2DBC)

## Status
Accepted

## Context
Redis instance definitions remain **static config** (`application.yml` + env vars, defined before startup — no runtime "add instance" UI). That decision removes the need for a datastore to manage instances.

However, Phase 1 also plans **saved views / filters / favorites** (persisted filter combinations, pinned keys), which must survive container restarts. No datastore was previously defined anywhere in the tech stack.

Two embedded options were considered:
1. **SQLite** — familiar file format, wide external tooling (`sqlite3` CLI), but Java's reactive (R2DBC) SQLite drivers are immature/unmaintained; using SQLite would force a blocking JDBC bridge, undermining the non-blocking architecture (ADR-003).
2. **H2** — embedded, file-mode, and has a mature, actively maintained `r2dbc-h2` driver that integrates natively with Spring WebFlux.

## Decision
Use **H2** in embedded file mode, accessed via **R2DBC** (`io.r2dbc:r2dbc-h2`), for UI-persisted state only:
- Saved views / filter combinations
- Favorites / pinned keys
- Other lightweight UI preferences added later

Redis instance definitions and credentials are **never** stored here — they stay in static config per the existing roadmap decision.

## Rationale
- **Reactive-native**: `r2dbc-h2` avoids the blocking bridge SQLite would require, staying consistent with ADR-003 (Spring WebFlux)
- **Zero ops burden**: a single file inside the container volume — no external DB process, matching the project's "lightweight, no bloat" positioning
- **Schema is simple**: 2-3 tables, so SQLite's tooling/portability advantage doesn't outweigh the reactive-driver gap
- **Optional by nature**: this store only holds convenience/UI state, never core functionality

## Consequences
- New dependencies: `io.r2dbc:r2dbc-h2`, `com.h2database:h2`
- Needs schema migrations even for a small schema (Flyway recommended, run via a bootstrap blocking connection — a well-established pattern even in reactive apps)
- The H2 file must be included in the Docker volume/backup story (`docker-compose.yml` volume mapping, documented in [DEVELOPMENT.md](../DEVELOPMENT.md))
- Graceful degradation: if the file/volume is unavailable, the app must still start with saved views/favorites disabled rather than failing to boot — Redis browsing is the core value, not UI state
