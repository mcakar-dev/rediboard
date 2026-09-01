# ADR-001: Project Name — RediBoard

## Status
Accepted

## Context
The project needed a name that is:
- Unique and not in use on GitHub or npm
- Professional and enterprise-suitable
- Memorable and short
- Clearly communicates its purpose (Redis management dashboard)

15 candidate names were evaluated including RediGaze, RedisScope, RedisDeck, KV-Lens, CrimsonUI, and others. Each was checked for GitHub repository availability, npm package conflicts, and overlap with existing well-known projects.

## Decision
The project name is **RediBoard**.

- **RediBoard** = Redis + Dashboard (portmanteau)
- Short, catchy, and immediately communicates the product's purpose
- No GitHub repositories with this name
- No npm packages with this name
- No conflicts with existing software projects

## Rationale
The user preferred RediBoard over other candidates. It strikes a balance between being descriptive (clearly a dashboard for Redis) and being concise (8 characters). The portmanteau is natural and easy to pronounce in any language.

## Consequences
- **Package name**: `io.github.mcakardev.rediboard` (reverse-domain GitHub Pages convention — hyphens in `mcakar-dev` aren't valid in Java identifiers, so the org segment drops the separator)
- **Docker image**: `ghcr.io/mcakar-dev/rediboard`
- **GitHub repository**: `mcakar-dev/rediboard`
- **npm scope**: `@rediboard/*` (if needed)
