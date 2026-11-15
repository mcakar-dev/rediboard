# API Reference — RediBoard

## Base URL

```
http://localhost:8080/api
```

## Content Type

All requests and responses use `application/json`.

---

## Instance Management

### List Instances

```http
GET /api/instances
```

**Response** `200 OK`

```json
[
  {
    "id": "localhost-6379-0",
    "name": "Local Redis",
    "host": "localhost",
    "port": 6379,
    "status": "CONNECTED",
    "mode": "STANDALONE",
    "readOnly": false
  }
]
```

> **Implemented** (`InstanceController`/`InstanceService`, see [ROADMAP.md](ROADMAP.md)). `id` is derived from the instance's `host:port/database`, not its display name — two instances configured with the same `name` still get distinct, stable ids and separate connections. `version`, `databases`, `totalKeys`, `usedMemory`, and `uptime` are not yet populated — they require the `INFO` metrics collection covered by the Dashboard & Monitoring roadmap section and will be added to this response then, not fabricated as placeholders now.

### Get Instance Details

```http
GET /api/instances/{instanceId}
```

**Response** `200 OK`

```json
{
  "id": "local-redis",
  "name": "Local Redis",
  "host": "localhost",
  "port": 6379,
  "status": "CONNECTED",
  "version": "7.2.4",
  "mode": "standalone",
  "databases": 16,
  "totalKeys": 15234,
  "usedMemory": "12.5M",
  "uptime": 86400,
  "os": "Linux 6.1.0-18-amd64 x86_64",
  "redisMode": "standalone",
  "connectedClients": 42,
  "maxMemory": "256M",
  "maxMemoryPolicy": "allkeys-lru",
  "opsPerSec": 1523,
  "hitRate": 0.95,
  "keyspaceInfo": {
    "db0": { "keys": 12500, "expires": 2800, "avgTtl": 3600 },
    "db1": { "keys": 2734, "expires": 400, "avgTtl": 7200 }
  }
}
```

### Test Connection

```http
POST /api/instances/{instanceId}/test
```

**Response** `200 OK`

```json
{
  "success": true,
  "latencyMs": 2,
  "version": "7.2.4",
  "mode": "STANDALONE",
  "databases": 16
}
```

---

## Key Operations

### List Keys (SCAN-based)

```http
GET /api/instances/{instanceId}/databases/{db}/keys
```

**Query Parameters**

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `pattern` | string | `*` | Glob pattern for key matching |
| `excludePattern` | string | — | Glob pattern to exclude keys |
| `type` | string | — | Filter by data type (`string`, `hash`, `list`, `set`, `zset`, `stream`) |
| `cursor` | string | `0` | SCAN cursor for pagination |
| `count` | int | `100` | Number of keys per page (hint to SCAN) |
| `sortBy` | string | `key` | Sort field (`key`, `type`, `ttl`, `size`) |
| `sortDir` | string | `asc` | Sort direction (`asc`, `desc`) |

**Response** `200 OK`

```json
{
  "cursor": "17",
  "hasMore": true,
  "totalEstimate": 15234,
  "keys": [
    {
      "key": "user:101:profile",
      "type": "hash",
      "ttl": 3600,
      "size": 256,
      "encoding": "ziplist"
    }
  ]
}
```

### Get Key Value

Behavior depends on type — no endpoint ever loads an entire large collection into memory at once (see [ADR-004](adr/004-scan-first-policy.md) and [ADR-013](adr/013-database-scoped-connections-and-binary-safe-keys.md)). Single-key endpoints accept `name` as a URL-encoded query parameter (`/key?name=...`) rather than a path variable so keys containing `/` (`%2F`), colons, or binary sequences route cleanly.

#### String

```http
GET /api/instances/{instanceId}/databases/{db}/key?name={key}&force=false
```

If `STRLEN` exceeds 1 MB (`1,048,576` bytes) and `force` is `false` (default), the value is omitted (`null`) and `valueTruncated: true` is returned. Fetch the full value explicitly with `&force=true`.

```json
{
  "key": "session:abc",
  "type": "string",
  "ttl": 3600,
  "size": 128,
  "memoryUsageBytes": 192,
  "encoding": "utf8",
  "valueTruncated": false,
  "value": "..."
}
```

#### Hash / Set / Sorted Set (cursor-paginated via `HSCAN`/`SSCAN`/`ZSCAN`)

```http
GET /api/instances/{instanceId}/databases/{db}/key?name={key}&cursor=0&count=100&pattern=*
```

**Hash Response (`200 OK`)**

```json
{
  "key": "big:hash:key",
  "type": "hash",
  "ttl": -1,
  "fieldCount": 1250000,
  "memoryUsageBytes": 45000000,
  "cursor": "4096",
  "hasMore": true,
  "value": {
    "field1": "value1",
    "field2": "value2"
  }
}
```

**Set Response (`200 OK`)**

```json
{
  "key": "user:1001:roles",
  "type": "set",
  "ttl": -1,
  "size": 3,
  "memoryUsageBytes": 192,
  "cursor": "0",
  "hasMore": false,
  "value": ["ADMIN", "OPERATOR", "USER"]
}
```

**Sorted Set Response (`200 OK`)**

```json
{
  "key": "leaderboard:global",
  "type": "zset",
  "ttl": -1,
  "size": 2,
  "memoryUsageBytes": 256,
  "cursor": "0",
  "hasMore": false,
  "value": [
    {
      "member": "alice",
      "score": 100.5
    },
    {
      "member": "bob",
      "score": 250.0
    }
  ]
}
```

#### Hash Field Mutations (`HSET` / `HDEL`)

```http
PUT /api/instances/{instanceId}/databases/{db}/key/hash/fields?name={key}
```

```json
{
  "field": "email",
  "value": "updated@example.com"
}
```

```http
DELETE /api/instances/{instanceId}/databases/{db}/key/hash/fields?name={key}&field={field}
```

**Response** `200 OK`

```json
{
  "key": "user:1001:profile",
  "affectedCount": 1
}
```

#### Set Member Mutations (`SADD` / `SREM`)

```http
POST /api/instances/{instanceId}/databases/{db}/key/set/members?name={key}
```

```json
{
  "members": ["AUDITOR"]
}
```

```http
DELETE /api/instances/{instanceId}/databases/{db}/key/set/members?name={key}&member={member}
```

**Response** `200 OK`

```json
{
  "key": "user:1001:roles",
  "affectedCount": 1
}
```

#### Sorted Set Member Mutations (`ZADD` / `ZREM`)

```http
PUT /api/instances/{instanceId}/databases/{db}/key/zset/members?name={key}
```

```json
{
  "member": "alice",
  "score": 150.0
}
```

```http
DELETE /api/instances/{instanceId}/databases/{db}/key/zset/members?name={key}&member={member}
```

**Response** `200 OK`

```json
{
  "key": "leaderboard:global",
  "affectedCount": 1
}
```

#### List (offset/limit-paginated via `LRANGE`, no native cursor exists for lists)

```http
GET /api/instances/{instanceId}/databases/{db}/key?name={key}&offset=0&limit=100
```

```json
{
  "key": "big:list:key",
  "type": "list",
  "ttl": -1,
  "length": 500000,
  "memoryUsageBytes": 16384,
  "offset": 0,
  "limit": 100,
  "hasMore": true,
  "value": ["item1", "item2"]
}
```

#### List Element Mutations (`LPUSH` / `RPUSH` / `LSET` / `LREM`)

```http
POST /api/instances/{instanceId}/databases/{db}/key/list/elements?name={key}
```

```json
{
  "position": "TAIL",
  "values": ["item3", "item4"]
}
```

```http
PUT /api/instances/{instanceId}/databases/{db}/key/list/elements?name={key}
```

```json
{
  "index": 0,
  "value": "updated-item1"
}
```

```http
DELETE /api/instances/{instanceId}/databases/{db}/key/list/elements?name={key}&value={value}&count=1
```

**Response** `200 OK`

```json
{
  "key": "big:list:key",
  "affectedCount": 1
}
```

#### Stream (ID-range-paginated via `XRANGE`)

```http
GET /api/instances/{instanceId}/databases/{db}/key?name={key}&start=-&end=%2B&count=100
```

```json
{
  "key": "events:orders",
  "type": "stream",
  "ttl": -1,
  "length": 5000,
  "memoryUsageBytes": 65536,
  "start": "-",
  "end": "+",
  "nextId": "1700000001000-0",
  "hasMore": true,
  "value": [
    {
      "id": "1700000000000-0",
      "fields": {
        "orderId": "101",
        "status": "CREATED"
      }
    }
  ]
}
```

#### Stream Entry Mutations (`XADD` / `XDEL`)

```http
POST /api/instances/{instanceId}/databases/{db}/key/stream/entries?name={key}
```

```json
{
  "id": "*",
  "fields": {
    "orderId": "102",
    "status": "PAID"
  }
}
```

**Response** `200 OK`

```json
{
  "key": "events:orders",
  "entryId": "1700000002000-0"
}
```

```http
DELETE /api/instances/{instanceId}/databases/{db}/key/stream/entries?name={key}&id={id}
```

**Response** `200 OK`

```json
{
  "key": "events:orders",
  "affectedCount": 1
}
```

### Create Key

```http
POST /api/instances/{instanceId}/databases/{db}/keys
```

**Request Body (String — Implemented in US-005)**

```json
{
  "key": "session:abc",
  "type": "string",
  "ttl": 3600,
  "value": "{\"userId\":\"101\"}"
}
```

**Response** `201 Created` (`StringKeyDetailResponse`)

### Update Key

```http
PUT /api/instances/{instanceId}/databases/{db}/key?name={key}
```

**Request Body (String — Implemented in US-005)**

```json
{
  "value": "{\"userId\":\"101\",\"updated\":true}",
  "ttl": 3600
}
```

**Response** `200 OK` (`StringKeyDetailResponse`)

### Delete Key

```http
DELETE /api/instances/{instanceId}/databases/{db}/key?name={key}
```

Executes non-blocking `UNLINK`. Returns `204 No Content` (or `404 KEY_NOT_FOUND` if the key does not exist).

### Bulk Operations

```http
POST /api/instances/{instanceId}/databases/{db}/keys/bulk
```

**Request Body**

```json
{
  "operation": "DELETE",
  "keys": ["temp:1", "temp:2", "temp:3"]
}
```

**Response** `200 OK`

```json
{
  "operation": "DELETE",
  "requestedCount": 3,
  "affectedCount": 3
}
```

Supported operations: `DELETE` (`UNLINK`), `SET_TTL` (`EXPIRE`, requires positive `ttl`), `REMOVE_TTL` (`PERSIST`), `EXPORT` (planned in `US-011`)

---

## Views & Filters

### List Saved Views

```http
GET /api/views
```

**Response** `200 OK`

```json
[
  {
    "id": "active-sessions",
    "name": "Active Sessions",
    "instanceId": "local-redis",
    "database": 0,
    "pattern": "session:*",
    "excludePattern": "session:*:expired",
    "type": null,
    "columns": ["key", "type", "ttl", "size"]
  }
]
```

### Create View

```http
POST /api/views
```

**Request Body**

```json
{
  "name": "Active Sessions",
  "instanceId": "local-redis",
  "database": 0,
  "pattern": "session:*",
  "excludePattern": "session:*:expired",
  "type": null,
  "columns": ["key", "type", "ttl", "size"]
}
```

### Delete View

```http
DELETE /api/views/{viewId}
```

---

## CLI / Command Execution

### Execute Command

```http
POST /api/instances/{instanceId}/databases/{db}/cli
```

**Request Body**

```json
{
  "command": "HGETALL user:101:profile"
}
```

**Response** `200 OK`

```json
{
  "command": "HGETALL user:101:profile",
  "executionTimeMs": 1,
  "result": {
    "type": "array",
    "value": ["name", "John Doe", "email", "john@example.com"]
  }
}
```

**Response** `403 Forbidden` (Dangerous command)

```json
{
  "error": "BLOCKED_COMMAND",
  "message": "Command FLUSHALL is blocked for safety. Use the Settings to override.",
  "command": "FLUSHALL"
}
```

---

## Monitoring

### Redis INFO

```http
GET /api/instances/{instanceId}/info
```

**Query Parameters**

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `section` | string | `all` | INFO section (`server`, `clients`, `memory`, `stats`, `keyspace`, `all`) |

### Slow Log

```http
GET /api/instances/{instanceId}/slowlog
```

**Query Parameters**

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `count` | int | `50` | Number of entries |

### Memory Stats

```http
GET /api/instances/{instanceId}/memory
```

### Connected Clients

```http
GET /api/instances/{instanceId}/clients
```

### System Configuration

```http
GET /api/config
```

Returns public server feature configuration exposed to the UI at runtime (controlled via `rediboard.cli.enabled` / `CLI_ENABLED`, defaulting to `true`). When `cliEnabled` is `false`, `POST /api/instances/{instanceId}/databases/{db}/cli` returns `403 Forbidden` with error code `CLI_DISABLED`.

**Response (200 OK)**

```json
{
  "cliEnabled": true
}
```

---

## WebSocket Endpoints

### Real-time Metrics

```
WS ws://localhost:8080/ws/instances/{instanceId}/metrics
```

**Message (Server → Client)** — pushed every 2 seconds

```json
{
  "timestamp": "2026-09-01T00:00:00Z",
  "connectedClients": 42,
  "usedMemory": 13107200,
  "opsPerSec": 1523,
  "hitRate": 0.95,
  "keyspace": {
    "db0": { "keys": 15234, "expires": 3200, "avgTtl": 3600 }
  }
}
```

### Pub/Sub Monitor

```
WS ws://localhost:8080/ws/instances/{instanceId}/pubsub
```

**Message (Client → Server)** — subscribe

```json
{
  "action": "SUBSCRIBE",
  "channels": ["notifications", "events:*"]
}
```

**Message (Server → Client)** — incoming message

```json
{
  "channel": "notifications",
  "message": "{\"type\":\"alert\",\"text\":\"Disk usage high\"}",
  "timestamp": "2026-09-01T00:00:00Z"
}
```

---

## Error Responses

All errors follow a consistent format:

```json
{
  "error": "ERROR_CODE",
  "message": "Human-readable description",
  "timestamp": "2026-09-01T00:00:00Z",
  "path": "/api/instances/local-redis/databases/0/keys/missing-key"
}
```

### Error Codes

| Code | HTTP Status | Description |
|------|-------------|-------------|
| `INSTANCE_NOT_FOUND` | 404 | Redis instance not found |
| `CONNECTION_FAILED` | 503 | Cannot connect to Redis instance |
| `KEY_NOT_FOUND` | 404 | Key does not exist |
| `BLOCKED_COMMAND` | 403 | Command is blocked for safety |
| `CLI_DISABLED` | 403 | CLI console is disabled by server configuration |
| `INVALID_REQUEST` | 400 | Invalid request body |
| `INTERNAL_ERROR` | 500 | Unexpected server error |
