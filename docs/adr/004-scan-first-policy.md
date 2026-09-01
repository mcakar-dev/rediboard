# ADR-004: SCAN-First Key Browsing Policy

## Status
Accepted

## Context
Redis provides two ways to enumerate keys:
- `KEYS pattern` — Returns all matching keys in a single blocking call. **O(N)** where N is the total number of keys in the database. Blocks the Redis event loop and can cause production outages on large databases.
- `SCAN cursor [MATCH pattern] [COUNT count]` — Iterates through keys incrementally with a cursor. Non-blocking, returns results in batches.

Many existing Redis GUIs use `KEYS *` under the hood, causing performance issues and even outages in production environments. This is a well-documented pain point in the Redis community.

## Decision
**All key browsing operations in RediBoard use `SCAN` exclusively.** There is no code path in the application that executes `KEYS *` against a Redis instance.

Additionally:
- The CLI console intercepts `KEYS` commands entered by users and displays a warning, suggesting the `SCAN` equivalent
- `KEYS` commands are not blocked entirely (for small databases or specific use cases) but require explicit user acknowledgment
- The same cursor-based principle extends to **values inside large collection keys**: `HSCAN`/`SSCAN`/`ZSCAN` paginate hash/set/sorted-set values instead of loading them in full, lists are paginated via `LRANGE` offset/limit, and oversized strings require an explicit fetch acknowledgment (see [API.md](../API.md))

## Rationale
- **Safety**: Prevents accidental production outages from O(N) blocking operations
- **Scalability**: Works on databases with millions of keys without memory or performance issues
- **User education**: Warns users about the dangers of `KEYS` and teaches them safer alternatives
- **Best practice**: Aligns with official Redis documentation recommendations

## Consequences
- **Approximate counts**: SCAN does not provide exact key counts; `DBSIZE` is used for totals
- **Consistency**: SCAN may return duplicate keys or miss keys that were added/removed during iteration — the UI handles deduplication
- **UX complexity**: Cursor-based pagination is less intuitive than offset-based — the UI abstracts this with infinite scroll or "Load More" buttons
- **Performance trade-off**: SCAN is slightly slower than KEYS for small databases (< 1000 keys) but this is negligible
- **Large values**: Collection-type values (hash/set/zset) are paginated the same way as the top-level keyspace — the API never loads an entire multi-million-field collection into memory at once
