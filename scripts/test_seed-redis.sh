#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly SCRIPT_DIR
readonly SCRIPT_UNDER_TEST="${SCRIPT_DIR}/seed-redis.sh"

PASS_COUNT=0
FAIL_COUNT=0
TEMP_BIN_DIR=""

cleanup_temp_dir() {
    if [[ -n "$TEMP_BIN_DIR" && -d "$TEMP_BIN_DIR" ]]; then
        rm -rf "$TEMP_BIN_DIR"
    fi
}
trap cleanup_temp_dir EXIT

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

if [[ ! -x "$SCRIPT_UNDER_TEST" ]]; then
    echo "❌ FAIL: ${SCRIPT_UNDER_TEST} must be executable"
    exit 1
fi

echo "=== Running tests for seed-redis.sh ==="

assert_exit_code "help flag exits 0" 0 "$SCRIPT_UNDER_TEST" -h
assert_output_contains "help output shows usage" "Usage: seed-redis.sh" "$SCRIPT_UNDER_TEST" --help
assert_output_contains "help output shows compose-file option" "--compose-file" "$SCRIPT_UNDER_TEST" --help

assert_exit_code "unknown flag exits 2" 2 "$SCRIPT_UNDER_TEST" --nonexistent
assert_exit_code "invalid scale exits 2" 2 "$SCRIPT_UNDER_TEST" --scale invalid
assert_exit_code "invalid port exits 2" 2 "$SCRIPT_UNDER_TEST" --port 99999
assert_exit_code "non-numeric port exits 2" 2 "$SCRIPT_UNDER_TEST" --port abc
assert_exit_code "compose-file missing argument exits 2" 2 "$SCRIPT_UNDER_TEST" -c
assert_exit_code "long compose-file missing argument exits 2" 2 "$SCRIPT_UNDER_TEST" --compose-file

assert_exit_code "dry-run exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run
assert_exit_code "dry-run with docker flag exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run --docker
assert_exit_code "dry-run with compose-file flag exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run -c docker/docker-compose.yml
assert_output_contains "dry-run contains SELECT 0" "SELECT 0" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "dry-run contains SELECT 1" "SELECT 1" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "dry-run contains SELECT 2" "SELECT 2" "$SCRIPT_UNDER_TEST" --dry-run

assert_output_contains "contains string command (SET)" "SET " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains hash command (HSET)" "HSET " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains list command (RPUSH or LPUSH)" "PUSH " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains set command (SADD)" "SADD " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains zset command (ZADD)" "ZADD " "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains stream command (XADD)" "XADD " "$SCRIPT_UNDER_TEST" --dry-run

assert_output_contains "contains nested user namespace" "user:" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "contains session namespace with TTL" "EXPIRE " "$SCRIPT_UNDER_TEST" --dry-run

assert_output_contains "reset includes FLUSHALL ASYNC" "FLUSHALL ASYNC" "$SCRIPT_UNDER_TEST" --dry-run --reset
assert_output_not_contains "standard dry-run does not include FLUSHALL" "FLUSHALL" "$SCRIPT_UNDER_TEST" --dry-run
assert_output_contains "reset-only includes FLUSHALL" "FLUSHALL ASYNC" "$SCRIPT_UNDER_TEST" --dry-run --reset-only
assert_output_not_contains "reset-only does not include seeding data" "HSET " "$SCRIPT_UNDER_TEST" --dry-run --reset-only

assert_exit_code "small scale exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run --scale small
assert_exit_code "large scale exits 0" 0 "$SCRIPT_UNDER_TEST" --dry-run --scale large

TEMP_BIN_DIR="$(mktemp -d)"
cat > "${TEMP_BIN_DIR}/redis-cli" <<'MOCK'
#!/usr/bin/env bash
set -euo pipefail
for arg in "$@"; do
    if [[ "$arg" == "-a" ]]; then
        echo "(error) ERR password must not be passed via -a"
        exit 0
    fi
done
input="$(cat)"
if [[ "${MOCK_REDIS_MODE:-ok}" == "noauth" ]]; then
    if [[ "$input" == "PING" ]]; then
        echo "PONG"
        exit 0
    fi
    echo "(error) NOAUTH Authentication required."
    exit 0
fi
if [[ "${MOCK_REDIS_MODE:-ok}" == "ping-fail" ]]; then
    echo "(error) NOAUTH Authentication required."
    exit 0
fi
if [[ "$input" == "PING" ]]; then
    if [[ "${REDISCLI_AUTH:-}" != "secret123" ]]; then
        echo "(error) NOAUTH expected REDISCLI_AUTH"
        exit 0
    fi
    echo "PONG"
elif [[ "$input" == *"DBSIZE"* ]]; then
    echo "OK"
    echo "42"
else
    echo "OK"
fi
MOCK
chmod +x "${TEMP_BIN_DIR}/redis-cli"

assert_exit_code "mocked redis-cli uses REDISCLI_AUTH and succeeds" 0 \
    env PATH="${TEMP_BIN_DIR}:${PATH}" MOCK_REDIS_MODE=ok "$SCRIPT_UNDER_TEST" -a secret123 --scale small
assert_output_contains "mocked redis-cli prints DB summary count" "DB 0: 42 keys" \
    env PATH="${TEMP_BIN_DIR}:${PATH}" MOCK_REDIS_MODE=ok "$SCRIPT_UNDER_TEST" -a secret123 --scale small
assert_exit_code "mocked redis-cli PING error fails non-zero" 1 \
    env PATH="${TEMP_BIN_DIR}:${PATH}" MOCK_REDIS_MODE=ping-fail "$SCRIPT_UNDER_TEST" -a secret123 --scale small
assert_exit_code "mocked redis-cli NOAUTH during batch fails non-zero" 1 \
    env PATH="${TEMP_BIN_DIR}:${PATH}" MOCK_REDIS_MODE=noauth "$SCRIPT_UNDER_TEST" -a secret123 --scale small

cat > "${TEMP_BIN_DIR}/docker" <<'MOCKDOCKER'
#!/usr/bin/env bash
set -euo pipefail
if [[ "${1:-}" == "compose" ]]; then
    shift
    if [[ "${1:-}" == "-f" ]]; then
        shift 2
    fi
    if [[ "${1:-}" == "ps" ]]; then
        echo "mock-redis-cid"
        exit 0
    fi
    if [[ "${1:-}" == "exec" ]]; then
        for arg in "$@"; do
            if [[ "$arg" == "REDISCLI_AUTH="* ]]; then
                echo "(error) ERR password must not be passed in argv"
                exit 1
            fi
        done
        input="$(cat)"
        if [[ "${MOCK_DOCKER_REQUIRE_AUTH:-false}" == "true" && "${REDISCLI_AUTH:-}" != "secret123" ]]; then
            echo "(error) NOAUTH expected REDISCLI_AUTH via environment"
            exit 0
        fi
        if [[ "$input" == "PING" ]]; then
            echo "PONG"
        elif [[ "$input" == *"DBSIZE"* ]]; then
            echo "OK"
            echo "17"
        else
            echo "OK"
        fi
        exit 0
    fi
fi
exit 0
MOCKDOCKER
chmod +x "${TEMP_BIN_DIR}/docker"

assert_exit_code "mocked docker without password succeeds on Bash 3.2" 0 \
    env PATH="${TEMP_BIN_DIR}:${PATH}" MOCK_DOCKER_REQUIRE_AUTH=false "$SCRIPT_UNDER_TEST" --docker --scale small
assert_exit_code "mocked docker with password avoids argv leak and passes env" 0 \
    env PATH="${TEMP_BIN_DIR}:${PATH}" MOCK_DOCKER_REQUIRE_AUTH=true "$SCRIPT_UNDER_TEST" --docker -a secret123 --scale small

cat > "${TEMP_BIN_DIR}/redis-cli-noperm" <<'MOCKNOPERM'
#!/usr/bin/env bash
set -euo pipefail
input="$(cat)"
if [[ "$input" == "PING" ]]; then
    echo "PONG"
else
    echo "(error) NOPERM this user has no permissions"
fi
MOCKNOPERM
chmod +x "${TEMP_BIN_DIR}/redis-cli-noperm"
ln -sf "${TEMP_BIN_DIR}/redis-cli-noperm" "${TEMP_BIN_DIR}/redis-cli"

assert_exit_code "mocked redis-cli NOPERM fails non-zero" 1 \
    env PATH="${TEMP_BIN_DIR}:${PATH}" "$SCRIPT_UNDER_TEST" --scale small

echo ""
echo "=== Test Summary: ${PASS_COUNT} passed, ${FAIL_COUNT} failed ==="

if [[ "$FAIL_COUNT" -gt 0 ]]; then
    exit 1
fi
