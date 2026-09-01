# ADR-003: Reactive Backend with Spring WebFlux

## Status
Accepted

## Context
The backend needs to handle multiple concurrent Redis connections, stream real-time metrics via WebSocket, and perform SCAN-based key browsing over potentially millions of keys — all without blocking threads or running out of memory.

Two approaches were considered:
1. **Spring MVC** (traditional blocking, thread-per-request)
2. **Spring WebFlux** (reactive, non-blocking, event-loop)

## Decision
Use **Spring WebFlux** as the web framework for the backend.

## Rationale
1. **Lettuce Alignment**: Lettuce (the chosen Redis client) is reactive-native. Using WebFlux means no blocking bridges (`block()` calls) are needed — the entire pipeline from HTTP request to Redis response is non-blocking.

2. **WebSocket Support**: WebFlux provides native reactive WebSocket support for streaming metrics. Spring MVC requires additional STOMP/SockJS configuration.

3. **SCAN Backpressure**: Redis SCAN returns results in an iterator-like fashion. Reactive Streams (`Flux<T>`) naturally model this with backpressure, preventing memory overflow when scanning millions of keys.

4. **Concurrency**: A single event-loop thread pool can handle hundreds of concurrent Redis connections without the thread-per-connection overhead of a blocking model.

5. **Proven Pattern**: Reactive web frameworks with WebFlux are a well-established architecture for data-intensive management UIs that require concurrent connections and real-time streaming.

## Consequences
- **Learning curve**: Developers must understand reactive programming patterns (`Mono`, `Flux`, `flatMap`, `switchIfEmpty`)
- **Debugging**: Stack traces in reactive code are less intuitive than in blocking code
- **Testing**: Reactive tests require `StepVerifier` from `reactor-test`
- **No Servlet API**: Cannot use Servlet-based libraries (e.g., traditional Spring Security filters need reactive equivalents)
