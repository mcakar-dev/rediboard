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

### Changed
- API approach switched from contract-first codegen to hand-written WebFlux controllers with the OpenAPI spec generated at runtime via springdoc-openapi (ADR-010, supersedes ADR-005)

### Removed
- Hand-written OpenAPI spec file (`rediboard-api.yaml`) — redundant with `docs/API.md` and the springdoc-generated runtime spec

### Infrastructure
- _Pending: Project scaffolding, CI/CD, Docker setup_
