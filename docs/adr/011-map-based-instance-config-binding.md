# ADR-011: Map-Based Binding for Static Redis Instance Configuration

## Status
Accepted

## Context
`RedisInstanceProperties.instances` was originally bound as a `List<Instance>`, with each field's default provided inline via YAML placeholder syntax (`${REDIS_INSTANCES_0_NAME:Local Redis}`, etc.).

This broke silently in the exact deployment pattern documented in README/DEVELOPMENT.md: overriding only a subset of fields via environment variables (e.g. `REDIS_INSTANCES_0_HOST` and `REDIS_INSTANCES_0_PORT`, leaving `name`, `password`, `database`, `ssl`, `readOnly` to fall back to `application.yml`). Spring Boot does not merge `@ConfigurationProperties` values across property sources for `List`/array bindings — only for `Map` bindings. Environment variables are a separate, higher-precedence property source than the classpath `application.yml`. When any env var partially populated a list index, Spring Boot bound that entire index from the env-var source alone, silently dropping every sibling field that only existed in the YAML source — those fields resolved to Java's type default (`null` for `String`, `0`/`false` for primitives) instead of the intended YAML default. This was caught by actually running the packaged Docker image end-to-end (`docker run` with only `REDIS_INSTANCES_0_HOST`/`_PORT` set), not by unit tests, since every existing test bound properties by supplying every field explicitly, which never exercises this cross-source merge behavior.

## Decision
`RedisInstanceProperties.instances` is bound as `Map<String, Instance>` (keyed by index string: `"0"`, `"1"`, ...) instead of `List<Instance>`. Spring Boot's `Binder` merges `@ConfigurationProperties` `Map` values across property sources correctly, so a partial override from environment variables now correctly falls back to `application.yml` for any field the environment doesn't provide.

All documented `REDIS_INSTANCES_n_*` environment variable names are unchanged — this is purely an internal binding-type change plus a YAML syntax change (sequence `- name: ...` to map `"0": { name: ... }`), not a change to the public configuration contract.

## Rationale
- Maps are the Spring Boot-recommended binding type specifically for this "partial override across sources" scenario; Lists/arrays are documented as not supporting it.
- Preserves every existing, already-documented environment variable name — no migration needed for existing deployments.
- `InstanceServiceImpl.listInstances()` sorts map entries by parsed integer key before mapping, so instance list order stays deterministic and matches the numeric index convention even though `Map` iteration order isn't inherently guaranteed.

## Consequences
- `RedisInstanceProperties.Instance` values are validated via `Map<String, @Valid Instance>` (cascading validation on map values) instead of `List<@Valid Instance>`.
- Any future instance-configuration work must keep using Map-based binding for the same reason — reverting to a List for convenience would silently reintroduce this exact bug.
- A permanent regression test (`RedisInstancePropertiesTest.PartialEnvironmentOverrideTest`) loads the real classpath `application.yml` with a partial override and asserts the un-overridden fields still resolve to their YAML defaults.
