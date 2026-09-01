# ADR-010: Code-First API with springdoc-openapi (Supersedes ADR-005)

## Status
Accepted — supersedes [ADR-005](005-contract-first-api.md)

## Context
[ADR-005](005-contract-first-api.md) chose Contract-First API design: write `rediboard-api.yaml` by hand, then generate Spring controller interfaces (`openapi-generator-maven-plugin`) and a TypeScript client (`@openapitools/openapi-generator-cli`) from it.

In practice, `openapi-generator-maven-plugin`'s Java generator targets Spring MVC first — reactive WebFlux support (`Mono`/`Flux` return types) needs custom templates and adds real friction for a Phase 1 API surface that's still changing frequently. Once the decision was made to write controllers by hand instead of generating them, keeping the hand-written yaml around would have created a third, unsynchronized copy of the API shape alongside the controllers themselves and [docs/API.md](../API.md).

## Decision
Controllers are written by hand directly against Spring WebFlux. `springdoc-openapi-starter-webflux-ui` (already a dependency) introspects the hand-written, annotated controllers and generates the OpenAPI spec **at runtime** (`/api-docs`, `/swagger-ui.html`). This generated spec — not a hand-maintained yaml file — is the canonical machine-readable contract, since it always reflects the real, deployed code.

`docs/API.md` remains the human-readable design reference, updated by hand alongside controller changes.

The hand-written `rediboard-api.yaml` file is removed.

## Rationale
- Removes the WebFlux/reactive codegen friction described above
- One less artifact to keep in sync manually — springdoc's generated spec can't go stale, since it's derived from the code itself
- `docs/API.md` already covers the "design reference for humans" role the yaml would have played
- Appropriate for the project's current stage — a small, early-stage codebase where the API shape is still fluid

## Consequences
- No compile-time guarantee that frontend and backend agree on the API shape (the trade-off vs. ADR-005's original goal)
- Frontend TypeScript types are not generated from a spec by default; a lightweight option (`openapi-typescript`, generating types only from the live `/api-docs` output) remains available later if drift becomes a real problem
- `docs/API.md` must be kept manually updated when controllers change — the exact discipline ADR-005 was designed to avoid
- If the project grows a multi-team/multi-consumer API surface later, revisit contract-first generation (ADR-005's original approach) — this decision is intentionally revisitable
