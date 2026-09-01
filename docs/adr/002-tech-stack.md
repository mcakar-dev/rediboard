# ADR-002: Technology Stack Selection

## Status
Accepted

## Context
A technology stack is needed for building a modern, web-based Redis management UI. The project should be maintainable, performant, and aligned with the developer's expertise.

## Decision

### Backend
- **Java 17** with **Spring Boot 3.x** and **Spring WebFlux**
- **Lettuce** as the reactive Redis client (via Spring Data Redis Reactive)
- **Maven** as the build tool
- **OpenAPI 3.0** for API documentation (generated at runtime via springdoc-openapi, see [ADR-010](010-code-first-api.md))
- **JUnit 5 + AssertJ + Mockito + Testcontainers** for testing

### Frontend
- **React 18+** with **TypeScript**
- **Vite** as the build tool
- **Shadcn/ui + Tailwind CSS** for UI components and styling
- **Zustand** for state management
- **TanStack Query** for data fetching
- **TanStack Table** for data tables
- **Monaco Editor** for CLI and code editing

### DevOps
- **GitHub Actions** for CI/CD
- **Docker + Jib** for containerization
- **Helm Charts** for Kubernetes deployment

## Rationale
- **Java 17 + Spring Boot**: Developer expertise, enterprise-grade ecosystem, proven track record for reactive web applications
- **Maven over Gradle**: Developer familiarity — reduced onboarding friction
- **Spring WebFlux over Spring MVC**: Non-blocking I/O matches Lettuce's reactive nature; essential for WebSocket streaming and handling concurrent SCAN operations without thread starvation
- **Lettuce over Jedis**: Lettuce is reactive-native, supports Cluster/Sentinel natively, and integrates seamlessly with Spring WebFlux
- **Shadcn/ui + Tailwind CSS**: Modern, lightweight, fully customizable — components are source-owned rather than imported from a monolithic library
- **Zustand over Redux**: Simpler API, less boilerplate, better React Hooks integration
- **Vite over Webpack**: Dramatically faster development builds and HMR

## Consequences
- Reactive programming model requires developers to understand `Mono<T>` / `Flux<T>` patterns
- Shadcn/ui components need to be individually installed — no monolithic import
- Maven multi-module setup requires careful POM management
- Contract-first OpenAPI requires maintaining the spec as the single source of truth (superseded — see [ADR-010](010-code-first-api.md))
