# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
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

### Changed
- API approach switched from contract-first codegen to hand-written WebFlux controllers with the OpenAPI spec generated at runtime via springdoc-openapi (ADR-010, supersedes ADR-005)
- `RedisInstance.id` (and `GET /api/instances` response `id`) now derived from the instance's `host:port/database` instead of its display name, so two instances configured with the same display name no longer collide on the same id or the same cached connection
- `InstanceServiceImpl.listInstances()` uses `flatMapSequential` instead of `flatMap` so the instance list order is stable across requests instead of shuffling with ping latency
- `RedisInstanceProperties.Instance.toString()` masks the password field (`<redacted>`/`<empty>`) instead of exposing it in logs
- `SlugUtils.slugify` falls back to a default slug (`"instance"`) for `null`/blank input instead of throwing or returning an empty string
- `LettuceRedisClientFactory`'s blocking connect now runs on `Schedulers.boundedElastic()` instead of the WebFlux event-loop thread
- Failed Redis connection attempts are now cached for a 5s cooldown (`RedisConnectionManager`) instead of retrying a blocking connect on every request while an instance is down
- `RedisConnectionManager.shutdown()` now closes the underlying `RedisClient` (not just the connection) via a new `LettuceConnection` wrapper, and logs (rather than silently swallows) any error encountered while closing
- `RedisInstanceProperties.instances` changed from `List<Instance>` to `Map<String, Instance>` (keyed by index string, e.g. `"0"`) — fixes a real bug where Spring Boot doesn't merge `@ConfigurationProperties` List/array bindings across property sources: overriding just `REDIS_INSTANCES_0_HOST`/`_PORT` via env vars silently nulled out `name` and reset other fields to Java defaults instead of falling back to the `application.yml` defaults, because env vars are a separate, higher-precedence source than the YAML file. Maps merge correctly across sources, so this now works as documented. All existing `REDIS_INSTANCES_n_*` env var names are unchanged (see [ADR-011](docs/adr/011-map-based-instance-config-binding.md))
- Added `OpenApiConfig` bean so the springdoc-generated spec has a proper title/description/version instead of the generic `"OpenAPI definition"`/`"v0"` defaults
- `InstanceServiceImpl.listInstances()` materializes to a `List` before building its `Flux` (was `Flux.fromStream(Stream)`, a non-repeatable-subscription anti-pattern) and breaks ties between non-numeric instance keys alphabetically instead of relying on incidental `Map` iteration order

### Removed
- Hand-written OpenAPI spec file (`rediboard-api.yaml`) — redundant with `docs/API.md` and the springdoc-generated runtime spec

### Infrastructure
- _Pending: TLS/SSL, SSH tunnel, cluster/sentinel support, periodic health-check polling, CLI console, key browser_
