# ADR-008: Command Safety Model — Denylist, Read-Only Mode, Allowlist

## Status
Accepted

## Context
The CLI console (and Key Browser mutation endpoints) can execute any Redis command. [ADR-004](004-scan-first-policy.md) established SCAN-first key browsing, but didn't address broader command safety. A hardcoded denylist limited to `FLUSHALL`, `FLUSHDB`, `DEBUG` is incomplete — commands like `SHUTDOWN`, `CONFIG SET`, `CLIENT KILL`, `CLUSTER FAILOVER`, `SCRIPT FLUSH`, `MODULE LOAD`, `REPLICAOF`, `ACL SETUSER`, and `MONITOR` are equally dangerous and currently unguarded.

RediBoard also runs **without authentication by default** ([ADR-009](009-optional-authentication.md)), so command safety is the primary protection layer for shared/team usage on a trusted network — it must work independently of whether auth is ever enabled.

## Decision

1. **Dynamic command classification** — on connecting to an instance, call Redis's `COMMAND` introspection to read each command's flags (`write`, `readonly`, `admin`, `noscript`, etc.) and build a classification table at runtime, instead of maintaining a fully hardcoded list. This survives new Redis versions/modules automatically.

2. **Static denylist override** — layered on top, an explicit denylist always blocks a fixed set of commands regardless of Redis-reported flags, since some destructive commands aren't flagged `admin` by Redis itself:
   `FLUSHALL`, `FLUSHDB`, `SHUTDOWN`, `CONFIG SET|REWRITE|RESETSTAT`, `CLIENT KILL|PAUSE`, `CLUSTER FAILOVER|RESET`, `SCRIPT FLUSH|KILL`, `FUNCTION FLUSH|KILL`, `MODULE LOAD|UNLOAD`, `REPLICAOF`, `SLAVEOF`, `ACL SETUSER|DELUSER|LOAD|SAVE`, `MONITOR`, `SWAPDB`, `DEBUG`.
   Some (e.g. `SHUTDOWN`) are blocked outright with no override; others (e.g. `FLUSHDB`) require an explicit confirmation dialog.

3. **Per-instance read-only mode** — an opt-in flag per Redis instance (e.g. `REDIS_INSTANCES_0_READONLY=true`), rather than one global switch. When set, every command classified `write` is rejected. This check is enforced **once, in the service layer** — shared by the CLI executor and the Key/Value REST endpoints — so Key Browser create/update/delete/TTL/bulk operations are blocked the same way as CLI `SET`/`DEL`/etc. Works fully independently of authentication.

4. **Optional strict allowlist mode** — a stricter alternative to the denylist that permits only an explicit safe command set. It is **available and usable even when authentication is disabled**, so a trusted-network deployment can be locked down to "browse only" without waiting for the auth system to ship.

5. `KEYS` handling is unchanged from ADR-004 (warn + require acknowledgment, not blocked).

## Rationale
Redis's own `COMMAND` introspection is more robust and future-proof than a fully hand-maintained list. The static override closes known gaps in Redis's own flagging (e.g. `FLUSHALL` is flagged `write`, not `admin`). Per-instance (not global) read-only mode matches real usage — teams often want some instances open and others protected. Making the allowlist available without auth supports the "solve my Redis browsing problem first" MVP priority while still allowing safer sharing before the auth system exists.

## Consequences
- Requires a command-classification service that queries and caches `COMMAND` output per instance connection
- Read-only enforcement must live in the shared service layer, not duplicated per controller
- Denylist entries need distinct UX treatment: always-blocked (e.g. `SHUTDOWN`) vs. confirm-to-proceed (e.g. `FLUSHDB`)
- Allowlist mode is a second, permit-only policy engine that must be kept in sync with the denylist's command taxonomy
