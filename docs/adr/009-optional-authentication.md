# ADR-009: Optional, Disabled-by-Default Authentication

## Status
Accepted

## Context
RediBoard's initial goal is solving local/team Redis browsing problems first, fully usable without any login. Full auth/RBAC (OAuth2/SSO, Redis ACL mapping) is planned for Phase 3 per the [Roadmap](../ROADMAP.md). Shipping Phase 1-2 with no security story at all is a gap for anyone who exposes the app beyond `localhost`.

## Decision
Authentication is **optional and disabled by default**, at every phase — including after Phase 3 auth ships. It is enabled via a single explicit flag (e.g. `REDIBOARD_AUTH_ENABLED=true`) plus provider configuration. Local/single-user usage must never require enabling auth to run the app.

Until auth ships (and even after, for users who choose not to enable it), the primary protections for shared/trusted-network usage are:
- The command safety model ([ADR-008](008-command-safety-model.md)): denylist, per-instance read-only mode, optional allowlist
- A documented recommendation ([README](../../README.md#security)) to front the app with a reverse proxy for any non-localhost exposure

## Rationale
Keeps zero-friction local use as the default experience — the stated MVP priority — while leaving a clear, additive path to secure multi-user deployments later without a breaking change.

## Consequences
- Phase 3 auth must be built as an optional Spring Security filter chain that's a no-op when disabled, not a hard dependency of the request pipeline
- The README "unauthenticated by default" warning must stay visible as long as this remains the default
- RBAC (Phase 3) only has meaning once auth is enabled; read-only mode (ADR-008) is the auth-independent equivalent for Phase 1/2
