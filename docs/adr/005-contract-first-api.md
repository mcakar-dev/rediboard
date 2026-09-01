# ADR-005: Contract-First API with OpenAPI

## Status
Superseded by [ADR-010](010-code-first-api.md) — controllers are hand-written; the OpenAPI spec is now generated at runtime by springdoc-openapi instead of hand-maintained.

## Context
The project has separate backend (Spring Boot) and frontend (React) modules that communicate via REST API. Keeping these in sync during rapid development is error-prone:
- Manual DTO changes on the backend may not be reflected in the frontend
- Endpoint URL changes can break the client silently
- Request/response shapes can drift between frontend and backend

Two approaches were considered:
1. **Code-First**: Write Java controllers, generate OpenAPI spec from annotations
2. **Contract-First**: Write OpenAPI spec first, generate both Java controller interfaces and TypeScript API clients

## Decision
Use **Contract-First** API design with **OpenAPI 3.0** as the single source of truth.

- The OpenAPI spec is maintained in `rediboard-server/src/main/resources/openapi/`
- Backend: Spring controller interfaces are generated from the spec (via `openapi-generator-maven-plugin`)
- Frontend: TypeScript Axios client is generated from the spec (via `@openapitools/openapi-generator-cli`)

## Rationale
1. **Type Safety**: Both backend and frontend are generated from the same spec — type mismatches are caught at build time
2. **API Documentation**: The OpenAPI spec doubles as API documentation (Swagger UI is served at `/swagger-ui.html`)
3. **Parallel Development**: Frontend and backend teams can work in parallel — the spec is the agreed contract
4. **Consistency**: Request/response shapes are guaranteed to match across the stack
5. **Industry Standard**: Contract-first API design is a proven pattern for projects with separate frontend and backend codebases, widely adopted across the open-source ecosystem

## Consequences
- **Spec maintenance**: The OpenAPI YAML files must be updated before any API change
- **Generated code**: Generated interfaces/clients should not be manually edited
- **Build dependency**: Both backend and frontend builds depend on the spec — spec changes trigger both builds
- **Learning curve**: Developers must understand OpenAPI 3.0 syntax for spec modifications
