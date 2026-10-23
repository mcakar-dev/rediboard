#!/usr/bin/env bash
set -euo pipefail

readonly SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly SCRIPT_UNDER_TEST="${SCRIPT_DIR}/seed-redis.sh"

PASS_COUNT=0
FAIL_COUNT=0

assert_exit_code() {
    local description="$1"
    local expected="$2"
    shift 2
    local actual=0
    "$@" >/dev/null 2>&1 || actual=$?
    if [[ "$actual" -eq "$expected" ]]; then
        echo "✅ PASS: ${description}"
        PASS_COUNT=$((PASS_COUNT + 1))
    else
        echo "❌ FAIL: ${description} (expected=${expected}, actual=${actual})"
        FAIL_COUNT=$((FAIL_COUNT + 1))
    fi
}

assert_output_contains() {
    local description="$1"
    local expected_pattern="$2"
    shift 2
    local output
    output="$("$@" 2>&1)" || true
    if [[ "$output" == *"$expected_pattern"* ]]; then
        echo "✅ PASS: ${description}"
        PASS_COUNT=$((PASS_COUNT + 1))
    else
        echo "❌ FAIL: ${description} (pattern '${expected_pattern}' not found in output)"
        FAIL_COUNT=$((FAIL_COUNT + 1))
    fi
}

assert_output_not_contains() {
    local description="$1"
    local unexpected_pattern="$2"
    shift 2
    local output
    output="$("$@" 2>&1)" || true
    if [[ "$output" != *"$unexpected_pattern"* ]]; then
        echo "✅ PASS: ${description}"
        PASS_COUNT=$((PASS_COUNT + 1))
    else
        echo "❌ FAIL: ${description} (unexpected pattern '${unexpected_pattern}' was found in output)"
        FAIL_COUNT=$((FAIL_COUNT + 1))
    fi
}

chmod +x "$SCRIPT_UNDER_TEST"

echo "=== Running tests for seed-redis.sh ==="

# 1. Help flag
assert_exit_code "help flag exits 0" 0 "$SCRIPT_UNDER_TEST" -h
assert_output_contains "help output shows usage" "Usage: seed-redis.sh" "$SCRIPT_UNDER_TEST" --help
assert_output_contains "help output shows compose-file option" "--compose-file" "$SCRIPT_UNDER_TEST" --help

# 2. Argument validation
assert_exit_code "unknown flag exits 2" 2 "$SCRIPT_UNDER_TEST" --nonexistent
assert_exit_code "invalid scale exits 2" 2 "$SCRIPT_UNDER_TEST" --scale invalid
assert_exit_code "invalid port exits 2" 2 "$SCRIPT_UNDER_TEST" --port 99999
assert_exit_code "non-numeric port exits 2" 2 "$SCRIPT_UNDER_TEST" --port abc
assert_exit_code "compose-file missing argument exits 2" 2 "$SCRIPT_UNDER_TEST" -c
assert_exit_code "long compose-file missing argument exits 2" 2 "$SCRIPT_UNDER_TEST" --compose-file

# 3. Dry-run execution
assert_exit_code "dry-run exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run
assert_exit_code "dry-run with docker flag exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run --docker
assert_exit_code "dry-run with compose-file flag exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run -c docker/docker-compose.yml
assert_output_contains "dry-run contains SELECT 0" "SELECT 0" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "dry-run contains SELECT 1" "SELECT 1" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "dry-run contains SELECT 2" "SELECT 2" "$SCRIPT_UNDER_TEST" --dry-run

# 4. Data types coverage
assert_output_contains "contains string command (SET)" "SET " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains hash command (HSET)" "HSET " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains list command (RPUSH or LPUSH)" "PUSH " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains set command (SADD)" "SADD " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains zset command (ZADD)" "ZADD " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains stream command (XADD)" "XADD " "$SCRIPT_UNDER_TEST" --dry-run

# 5. Namespace hierarchy check
assert_output_contains "contains nested user namespace" "user:" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains session namespace with TTL" "EXPIRE " "$SCRIPT_UNDER_TEST" --dry-run

# 6. Reset behavior
assert_output_contains "reset includes FLUSHALL ASYNC" "FLUSHALL ASYNC" "$SCRIPT_UNDER_TEST" --dry-run --reset
assert_output_not_contains "standard dry-run does not include FLUSHALL" "FLUSHALL" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "reset-only includes FLUSHALL" "FLUSHALL ASYNC" "$SCRIPT_UNDER_TEST" --dry-run --reset-only
assert_output_not_contains "reset-only does not include seeding data" "HSET " "$SCRIPT_UNDER_TEST" --dry-run --reset-only

# 7. Scale parameter
assert_exit_code "small scale exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run --scale small
assert_exit_code "large scale exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run --scale large

echo ""
echo "=== Test Summary: ${PASS_COUNT} passed, ${FAIL_COUNT} failed ==="

if [[ "$FAIL_COUNT" -gt 0 ]]; then
    exit 1
fi
