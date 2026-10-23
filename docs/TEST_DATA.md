# Test Data & Seeding Guide — RediBoard

This guide explains how to wipe existing Redis data and generate realistic, diverse test datasets across multiple logical databases (`DB 0–2`) using [`scripts/seed-redis.sh`](../scripts/seed-redis.sh).

---

## 1. Overview & Purpose

RediBoard provides rich visualization and management features that require diverse data structures to evaluate effectively:
* **US-003 Database Scoping:** Navigating between isolated logical databases (`DB 0`, `DB 1`, `DB 2`).
* **US-004 Key Browser:** Safe cursor-based `SCAN`, data type filters, and `:` namespace tree hierarchy.
* **US-005 to US-008 Data Type Editors:** Inspecting and editing Strings (with TTLs), Hashes, Lists, Sets, Sorted Sets, and Streams.

The seeding script generates synthetic data modeling a real-world multi-tier application (domain entities, caching layers, and worker queues) and provides a fast, one-command mechanism to reset your Redis instance to a known baseline.

---

## 2. Quick Start Commands

All commands are run from the repository root:

```bash
# 1. Reset all data (FLUSHALL ASYNC) and seed with the default dataset (~250 keys)
./scripts/seed-redis.sh --reset

# 2. When using Docker Compose (executes inside container without requiring local redis-cli)
./scripts/seed-redis.sh --docker --reset

# 3. Wipe all databases to zero without seeding
./scripts/seed-redis.sh --reset-only

# 4. Generate a larger dataset (~1,000+ keys) to test scrolling and pagination
./scripts/seed-redis.sh --scale large --reset

# 5. Print commands to stdout without executing (dry-run mode)
./scripts/seed-redis.sh --dry-run
```

---

## 3. CLI Options Reference

```
Usage: seed-redis.sh [OPTIONS]

Options:
    -h, --help            Show usage and options
    -H, --host HOST       Redis host (default: 127.0.0.1 or $REDIS_HOST)
    -p, --port PORT       Redis port (default: 6379 or $REDIS_PORT)
    -a, --password PASS   Redis password (or $REDIS_PASSWORD)
    -u, --user USER       Redis ACL username (or $REDIS_USER)
    -s, --scale SCALE     Data scale: small, medium, large (default: medium)
    --reset               Execute FLUSHALL ASYNC before seeding
    --reset-only          Execute FLUSHALL ASYNC and exit without seeding
    --dry-run             Print generated Redis commands to stdout without executing
    --docker              Route execution through Docker (auto-detects compose service or container)
    -c, --compose-file F  Path to Docker Compose YAML file (implies --docker)
```

### Scale Profiles

| Profile | Target Key Count | Recommended Use Case |
|---|---|---|
| `small` | ~50 keys | Quick sanity check, lightweight smoke testing |
| `medium` (default) | ~250 keys | Standard local development, testing tree view and filters |
| `large` | ~1,000+ keys | Stress testing cursor pagination ("Load More") and performance |

---

## 4. Test Dataset Architecture

The test dataset spans all 6 Redis data types and is partitioned across 3 logical databases:

### Database 0 — Primary Domain & Application Data

| Key Pattern | Redis Type | TTL | Description | Sample Content |
|---|---|---|---|---|
| `user:<id>:profile` | `hash` | None | User profile entity | `name`, `email`, `role`, `status: ACTIVE` |
| `user:<id>:settings` | `hash` | None | User preferences | `theme: dark`, `locale: en_US`, `notifications: true` |
| `user:<id>:roles` | `set` | None | User authorization roles | `USER`, `ADMIN`, `OPERATOR` |
| `session:token:tok_<id>` | `string` | 300s–7500s | Authenticated user sessions | JSON: `{"userId": "1001", "active": true}` |
| `orders:pending` | `list` | None | Pending order queue | JSON: `{"orderId": "ORD-1001", "amount": 25}` |
| `orders:processed` | `list` | None | Fulfilled orders history | JSON: `{"orderId": "ORD-DONE-1002", "status": "SHIPPED"}` |
| `leaderboard:global` | `zset` | None | Gamification scores | Scores: `1000`–`3500`, members: `user:1001` |
| `analytics:daily:active_users` | `set` | None | Active user set | Unique members: `user:1001`, `user:1002` |
| `events:audit_log` | `stream` | None | Audit log event stream | Entries: `user_id`, `action: AUTH_LOGIN`, `client: web` |
| `app:version` | `string` | None | Application metadata | `"0.1.0"` (flat root-level key) |
| `app:maintenance_mode` | `string` | None | System feature flag | `"false"` (flat root-level key) |

### Database 1 — Caching & Rate Limiting

| Key Pattern | Redis Type | TTL | Description | Sample Content |
|---|---|---|---|---|
| `cache:api:users:<id>` | `string` | 60s–240s | Cached API response payload | JSON: `{"id": "1001", "cachedAt": 1700000000}` |
| `cache:api:config:features` | `string` | 86400s (24h) | Global feature toggles | JSON: `{"enableSearch": true, "analytics": true}` |
| `ratelimit:ip:<ip>` | `string` | 60s | Sliding-window request counter | Numeric counter: `"3"`, `"6"`, `"9"` |
| `lock:cron:nightly_cleanup` | `string` | 60s | Distributed execution lock | `"job_runner_1"` |

### Database 2 — Worker Queues & Telemetry

| Key Pattern | Redis Type | TTL | Description | Sample Content |
|---|---|---|---|---|
| `queue:notifications:default` | `list` | None | Background email dispatch queue | JSON: `{"id": "ntf-1", "channel": "email"}` |
| `queue:notifications:high` | `list` | None | High-priority SMS notification queue | JSON: `{"id": "alert-3", "priority": "URGENT"}` |
| `telemetry:metrics` | `stream` | None | Server health time-series telemetry | Entries: `host: srv-1`, `cpu: 25`, `memory: 45` |
| `deadletter:jobs` | `list` | None | Dead letter failure queue | JSON: `{"jobId": "dlq-fail-001", "reason": "TimeoutException"}` |

---

## 5. Script Automated Test Suite

The seed script includes an automated test harness to prevent regressions in argument parsing, command generation, and formatting:

```bash
# Run the test suite:
./scripts/test_seed-redis.sh
```

**Test Coverage:**
* Help and usage output (`--help`, `-h`)
* Input validation (invalid port numbers, out-of-range ports, invalid scale names)
* Flag combinations (`--reset`, `--reset-only`, `--dry-run`, `--scale`)
* Data type completeness (`SET`, `HSET`, `RPUSH`, `SADD`, `ZADD`, `XADD`, `EXPIRE`)
* Multi-database partitioning (`SELECT 0`, `SELECT 1`, `SELECT 2`)
