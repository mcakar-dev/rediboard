# Architecture Decision Records — RediBoard

This directory contains Architecture Decision Records (ADRs) for the RediBoard project.

ADRs document significant architectural decisions made during the project lifecycle. Each ADR captures the context, decision, rationale, and consequences of a specific architectural choice.

## Index

| ID | Title | Status | Date |
|----|-------|--------|------|
| [ADR-001](001-project-name.md) | Project Name: RediBoard | Accepted | 2026-09-01 |
| [ADR-002](002-tech-stack.md) | Technology Stack Selection (updated for direct Lettuce, opt-in Swagger, Tailwind UI) | Accepted | 2026-09-01 |
| [ADR-003](003-reactive-backend.md) | Reactive Backend with Spring WebFlux | Accepted | 2026-09-01 |
| [ADR-004](004-scan-first-policy.md) | SCAN-First Key Browsing Policy | Accepted | 2026-09-01 |
| [ADR-005](005-contract-first-api.md) | Contract-First API with OpenAPI | Superseded by ADR-010 | 2026-09-01 |
| [ADR-006](006-ui-library.md) | UI Library: Shadcn/ui + Tailwind CSS | Superseded by ADR-012 | 2026-09-01 |
| [ADR-007](007-embedded-persistence.md) | Embedded Persistence for Saved Views (H2/R2DBC, `boundedElastic`, graceful degradation) | Accepted (Amended) | 2026-09-01 |
| [ADR-008](008-command-safety-model.md) | Command Safety Model: Denylist, Read-Only Mode, Allowlist | Accepted | 2026-09-01 |
| [ADR-009](009-optional-authentication.md) | Optional, Disabled-by-Default Authentication | Accepted | 2026-09-01 |
| [ADR-010](010-code-first-api.md) | Code-First API with springdoc-openapi (supersedes ADR-005) | Accepted | 2026-09-02 |
| [ADR-011](011-map-based-instance-config-binding.md) | Map-Based Binding for Static Redis Instance Configuration | Accepted | 2026-09-03 |
| [ADR-012](012-hand-built-tailwind-components.md) | Hand-Built Tailwind Components & DataTable Virtualization (supersedes ADR-006) | Accepted (Amended) | 2026-09-04 |
| [ADR-013](013-database-scoped-connections-and-binary-safe-keys.md) | Database-Scoped Connections, Key Routing & Adaptive SCAN (shared client, `StringCodec.UTF8`) | Accepted (Amended) | 2026-10-18 |

## ADR Template

When adding a new ADR, use this template:

```markdown
# ADR-NNN: Title

## Status
Proposed | Accepted | Deprecated | Superseded

## Context
What is the issue that we're seeing that is motivating this decision?

## Decision
What is the change that we're proposing and/or doing?

## Rationale
Why is this the best choice among the alternatives?

## Consequences
What becomes easier or more difficult to do because of this change?
```
