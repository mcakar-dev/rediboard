# ADR-002: Technology Stack Selection

## Status
Accepted

## Context
A technology stack is needed for building a modern, web-based Redis management UI. The project should be maintainable, performant, and aligned with the developer's expertise.

## Decision

### Backend
- **Java 17** with **Spring Boot 3.x** and **Spring WebFlux**
- **Lettuce** (`io.lettuce:lettuce-core`) directly as the reactive Redis client with a single shared `RedisClient` bean (`RedisConfig`)
- **Maven** as the build tool
- **OpenAPI 3.0** for API documentation (runtime generation via `springdoc-openapi`, disabled by default — opt-in via env vars, see [ADR-010](010-code-first-api.md))
- **JUnit 5 + AssertJ + Mockito + Testcontainers** for testing

### Frontend
- **React 19** with **TypeScript**
- **Vite** as the build tool
- **Tailwind CSS** for styling, with hand-built components rather than a component library (see [ADR-012](012-hand-built-tailwind-components.md), supersedes this ADR's original Shadcn/ui choice)
- **Zustand** for state management
- **React Router** for client-side routing
- **TanStack Query** for data fetching
- **TanStack Table** for data tables
- **Hand-built Tailwind CLI console & `<textarea>` / `ValueInspector`** (Monaco Editor was evaluated initially but never adopted to keep bundle weight minimal)

### DevOps
- **GitHub Actions** for CI/CD
- **Docker + Jib** for containerization
- **Helm Charts** for Kubernetes deployment

## Rationale
- **Java 17 + Spring Boot**: Developer expertise, enterprise-grade ecosystem, proven track record for reactive web applications
- **Maven over Gradle**: Developer familiarity — reduced onboarding friction
- **Spring WebFlux over Spring MVC**: Non-blocking I/O matches Lettuce's reactive nature; essential for WebSocket streaming and handling concurrent SCAN operations without thread starvation
- **Lettuce over Jedis**: Lettuce is reactive-native, supports Cluster/Sentinel natively, and integrates seamlessly with Spring WebFlux
- **Shadcn/ui + Tailwind CSS → Tailwind CSS only**: Modern, lightweight, fully customizable; the Shadcn/ui component layer was dropped in practice once the UI Shell was built by hand (see [ADR-012](012-hand-built-tailwind-components.md))
- **Zustand over Redux**: Simpler API, less boilerplate, better React Hooks integration
- **React Router**: De facto standard for client-side routing in React SPAs, needed once the app grew beyond a single page (UI Shell's sidebar navigation and breadcrumbs)
- **Vite over Webpack**: Dramatically faster development builds and HMR

## Consequences
- Reactive programming model requires developers to understand `Mono<T>` / `Flux<T>` patterns
- Shadcn/ui components need to be individually installed — no monolithic import (superseded — see [ADR-012](012-hand-built-tailwind-components.md))
- Maven multi-module setup requires careful POM management
- Contract-first OpenAPI requires maintaining the spec as the single source of truth (superseded — see [ADR-010](010-code-first-api.md))
