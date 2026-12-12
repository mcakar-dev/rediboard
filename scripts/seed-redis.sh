#!/usr/bin/env bash
set -euo pipefail

SCRIPT_NAME="$(basename "${BASH_SOURCE[0]}")"
readonly SCRIPT_NAME
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly SCRIPT_DIR
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
readonly REPO_ROOT
readonly LOG_PREFIX="[${SCRIPT_NAME}]"

REDIS_HOST="${REDIS_HOST:-127.0.0.1}"
REDIS_PORT="${REDIS_PORT:-6379}"
REDIS_PASSWORD="${REDIS_PASSWORD:-}"
REDIS_USER="${REDIS_USER:-}"
SCALE="medium"
RESET=false
RESET_ONLY=false
DRY_RUN=false
USE_DOCKER=false
COMPOSE_FILE="${COMPOSE_FILE:-}"

DOCKER_TARGET_TYPE=""
DOCKER_TARGET_REF=""

log_info()  { echo "${LOG_PREFIX} INFO:  $*" >&2; }
log_warn()  { echo "${LOG_PREFIX} WARN:  $*" >&2; }
log_error() { echo "${LOG_PREFIX} ERROR: $*" >&2; }

die() {
    log_error "$1"
    exit "${2:-1}"
}

usage() {
    cat <<EOF
Usage: ${SCRIPT_NAME} [OPTIONS]

Description:
    Seeds Redis with diverse, realistic test data across all 6 data types
    (string, hash, list, set, zset, stream) across multiple logical databases (DB 0-2).

Options:
    -h, --help            Show this help message
    -H, --host HOST       Redis host (default: 127.0.0.1 or \$REDIS_HOST)
    -p, --port PORT       Redis port (default: 6379 or \$REDIS_PORT)
    -a, --password PASS   Redis password (or \$REDIS_PASSWORD)
    -u, --user USER       Redis ACL username (or \$REDIS_USER)
    -s, --scale SCALE     Data scale: small, medium, large (default: medium)
    --reset               Execute FLUSHALL ASYNC before seeding
    --reset-only          Execute FLUSHALL ASYNC and exit without seeding
    --dry-run             Print generated Redis commands to stdout without executing
    --docker              Route execution through Docker (auto-detects compose service or container)
    -c, --compose-file F  Path to Docker Compose YAML file (implies --docker)

Examples:
    ${SCRIPT_NAME} --reset
    ${SCRIPT_NAME} --scale large --reset
    ${SCRIPT_NAME} --reset-only
    ${SCRIPT_NAME} --dry-run
    ${SCRIPT_NAME} --docker --reset
    ${SCRIPT_NAME} -c docker/docker-compose.yml --scale large --reset
EOF
}

parse_args() {
    while [[ $# -gt 0 ]]; do
        case "$1" in
            -h|--help)
                usage
                exit 0
                ;;
            -H|--host)
                [[ $# -ge 2 && -n "$2" ]] || die "Option $1 requires a host argument" 2
                REDIS_HOST="$2"
                shift 2
                ;;
            -p|--port)
                [[ $# -ge 2 && -n "$2" ]] || die "Option $1 requires a port argument" 2
                REDIS_PORT="$2"
                shift 2
                ;;
            -a|--password)
                [[ $# -ge 2 ]] || die "Option $1 requires a password argument" 2
                REDIS_PASSWORD="$2"
                shift 2
                ;;
            -u|--user)
                [[ $# -ge 2 && -n "$2" ]] || die "Option $1 requires a user argument" 2
                REDIS_USER="$2"
                shift 2
                ;;
            -s|--scale)
                [[ $# -ge 2 && -n "$2" ]] || die "Option $1 requires a scale argument" 2
                SCALE="$2"
                shift 2
                ;;
            --reset)
                RESET=true
                shift
                ;;
            --reset-only)
                RESET_ONLY=true
                RESET=true
                shift
                ;;
            --dry-run)
                DRY_RUN=true
                shift
                ;;
            --docker)
                USE_DOCKER=true
                shift
                ;;
            -c|--compose-file)
                [[ $# -ge 2 && -n "$2" ]] || die "Option $1 requires a compose file argument" 2
                COMPOSE_FILE="$2"
                USE_DOCKER=true
                shift 2
                ;;
            *)
                log_error "Unknown option: $1"
                usage >&2
                exit 2
                ;;
        esac
    done
}

validate_inputs() {
    if ! [[ "$REDIS_PORT" =~ ^[0-9]+$ ]] || [[ "$REDIS_PORT" -lt 1 ]] || [[ "$REDIS_PORT" -gt 65535 ]]; then
        die "Invalid port '${REDIS_PORT}'. Must be an integer between 1 and 65535." 2
    fi

    case "$SCALE" in
        small|medium|large) ;;
        *) die "Invalid scale '${SCALE}'. Must be one of: small, medium, large." 2 ;;
    esac
}

get_scale_limit() {
    case "$SCALE" in
        small)  echo 5 ;;
        medium) echo 25 ;;
        large)  echo 100 ;;
    esac
}

generate_db0_commands() {
    local count
    count="$(get_scale_limit)"

    cat <<EOF
SELECT 0
SET app:version "0.2.0"
SET app:maintenance_mode "false"
SET app:welcome_message "Welcome to RediBoard Redis Studio!"
EOF

    local i
    for ((i = 1; i <= count; i++)); do
        local user_id="100${i}"
        local score=$((1000 + i * 25))
        local ttl_seconds=$((300 + (i % 5) * 1800))

        echo "HSET user:${user_id}:profile id \"${user_id}\" name \"User ${i}\" email \"user${i}@example.com\" role \"ENGINEER\" status \"ACTIVE\""
        echo "HSET user:${user_id}:settings theme \"dark\" notifications \"true\" locale \"en_US\" timezone \"UTC\""
        echo "SADD user:${user_id}:roles \"USER\""
        if (( i % 5 == 0 )); then
            echo "SADD user:${user_id}:roles \"ADMIN\""
        elif (( i % 2 == 0 )); then
            echo "SADD user:${user_id}:roles \"OPERATOR\""
        fi

        echo "SET session:token:tok_${user_id} \"{\\\"userId\\\":\\\"${user_id}\\\",\\\"active\\\":true,\\\"created\\\":1700000000}\""
        echo "EXPIRE session:token:tok_${user_id} ${ttl_seconds}"

        echo "RPUSH orders:pending \"{\\\"orderId\\\":\\\"ORD-${user_id}\\\",\\\"amount\\\":$((10 + i * 5))}\""
        if (( i % 2 == 0 )); then
            echo "RPUSH orders:processed \"{\\\"orderId\\\":\\\"ORD-DONE-${user_id}\\\",\\\"status\\\":\\\"SHIPPED\\\"}\""
        fi

        echo "ZADD leaderboard:global ${score} \"user:${user_id}\""
        echo "SADD analytics:daily:active_users \"user:${user_id}\""
        echo "XADD events:audit_log * user_id \"${user_id}\" action \"AUTH_LOGIN\" status \"SUCCESS\" client \"web\""
    done
}

generate_db1_commands() {
    local count
    count="$(get_scale_limit)"

    cat <<EOF
SELECT 1
SET cache:api:config:features "{\"enableSearch\":true,\"maxBatchSize\":500,\"analytics\":true}"
EXPIRE cache:api:config:features 86400
SET lock:cron:nightly_cleanup "job_runner_1"
EXPIRE lock:cron:nightly_cleanup 60
EOF

    local i
    for ((i = 1; i <= count; i++)); do
        local user_id="100${i}"
        local cache_ttl=$((60 + (i % 4) * 60))
        echo "SET cache:api:users:${user_id} \"{\\\"id\\\":\\\"${user_id}\\\",\\\"cachedAt\\\":1700000000}\""
        echo "EXPIRE cache:api:users:${user_id} ${cache_ttl}"
        echo "SET ratelimit:ip:192.168.1.${i} \"$((i * 3))\""
        echo "EXPIRE ratelimit:ip:192.168.1.${i} 60"
    done
}

generate_db2_commands() {
    local count
    count="$(get_scale_limit)"

    cat <<EOF
SELECT 2
EOF

    local i
    for ((i = 1; i <= count; i++)); do
        echo "RPUSH queue:notifications:default \"{\\\"id\\\":\\\"ntf-${i}\\\",\\\"channel\\\":\\\"email\\\",\\\"target\\\":\\\"user${i}@example.com\\\"}\""
        if (( i % 3 == 0 )); then
            echo "RPUSH queue:notifications:high \"{\\\"id\\\":\\\"alert-${i}\\\",\\\"channel\\\":\\\"sms\\\",\\\"priority\\\":\\\"URGENT\\\"}\""
        fi
        echo "XADD telemetry:metrics * host \"srv-${i}\" cpu \"$((20 + (i % 60)))\" memory \"$((40 + (i % 50)))\" status \"OK\""
    done

    echo "RPUSH deadletter:jobs \"{\\\"jobId\\\":\\\"dlq-fail-001\\\",\\\"reason\\\":\\\"TimeoutException\\\"}\""
}

generate_all_commands() {
    if [[ "$RESET" == "true" ]]; then
        echo "FLUSHALL ASYNC"
    fi

    if [[ "$RESET_ONLY" == "true" ]]; then
        return
    fi

    generate_db0_commands
    generate_db1_commands
    generate_db2_commands
}

first_line() {
    awk 'NR==1 { print }'
}

resolve_docker_redis_target() {
    if [[ -n "$COMPOSE_FILE" ]]; then
        [[ -f "$COMPOSE_FILE" ]] || die "Specified compose file not found: ${COMPOSE_FILE}" 1
        local services
        services="$(docker compose -f "$COMPOSE_FILE" config --services 2>/dev/null || true)"
        if ! grep -qx "redis" <<<"$services"; then
            die "Compose file '${COMPOSE_FILE}' does not define a 'redis' service." 1
        fi
        DOCKER_TARGET_TYPE="compose"
        DOCKER_TARGET_REF="$COMPOSE_FILE"
        return 0
    fi

    local candidate
    local candidates=(
        "docker/docker-compose.yml"
        "docker/docker-compose.dev.yml"
        "docker-compose.yml"
        "${REPO_ROOT}/docker/docker-compose.yml"
        "${REPO_ROOT}/docker/docker-compose.dev.yml"
        "${REPO_ROOT}/docker-compose.yml"
    )

    for candidate in "${candidates[@]}"; do
        if [[ -f "$candidate" ]]; then
            local service_ids
            service_ids="$(docker compose -f "$candidate" ps -q redis 2>/dev/null || true)"
            if grep -q . <<<"$service_ids"; then
                DOCKER_TARGET_TYPE="compose"
                DOCKER_TARGET_REF="$candidate"
                return 0
            fi
        fi
    done

    local container_id
    container_id="$(docker ps --filter "name=rediboard-redis-1" --filter "status=running" --format "{{.ID}}" 2>/dev/null | first_line)"
    if [[ -z "$container_id" ]]; then
        container_id="$(docker ps --filter "name=rediboard-dev-redis-1" --filter "status=running" --format "{{.ID}}" 2>/dev/null | first_line)"
    fi
    if [[ -z "$container_id" ]]; then
        container_id="$(docker ps --filter "name=docker-redis-1" --filter "status=running" --format "{{.ID}}" 2>/dev/null | first_line)"
    fi
    if [[ -z "$container_id" ]]; then
        container_id="$(docker ps --filter "name=redis" --filter "status=running" --format "{{.ID}}" 2>/dev/null | first_line)"
    fi
    if [[ -z "$container_id" ]]; then
        container_id="$(docker ps --filter "ancestor=redis:7-alpine" --filter "status=running" --format "{{.ID}}" 2>/dev/null | first_line)"
    fi

    if [[ -n "$container_id" ]]; then
        DOCKER_TARGET_TYPE="container"
        DOCKER_TARGET_REF="$container_id"
        return 0
    fi

    die "No active Redis Compose service or Docker container detected. Specify --compose-file or ensure container is running." 1
}

readonly REDIS_ERROR_PATTERN='^\(error\)|^(ERR|NOAUTH|NOPERM|READONLY|WRONGTYPE|WRONGPASS|OOM|BUSY|LOADING|MISCONF) '

run_redis_cli() {
    local cmd=()
    if [[ "$USE_DOCKER" == "true" ]]; then
        if [[ "$DOCKER_TARGET_TYPE" == "compose" ]]; then
            cmd=(docker compose -f "$DOCKER_TARGET_REF" exec -T)
            if [[ -n "$REDIS_PASSWORD" ]]; then
                cmd+=(-e REDISCLI_AUTH)
            fi
            cmd+=(redis redis-cli)
        elif [[ "$DOCKER_TARGET_TYPE" == "container" ]]; then
            cmd=(docker exec -i)
            if [[ -n "$REDIS_PASSWORD" ]]; then
                cmd+=(-e REDISCLI_AUTH)
            fi
            cmd+=("$DOCKER_TARGET_REF" redis-cli)
        else
            cmd=(docker compose exec -T)
            if [[ -n "$REDIS_PASSWORD" ]]; then
                cmd+=(-e REDISCLI_AUTH)
            fi
            cmd+=(redis redis-cli)
        fi
        if [[ -n "$REDIS_USER" ]]; then
            cmd+=(--user "$REDIS_USER")
        fi
        if [[ -n "$REDIS_PASSWORD" ]]; then
            REDISCLI_AUTH="$REDIS_PASSWORD" "${cmd[@]}"
        else
            "${cmd[@]}"
        fi
        return
    fi

    cmd=(redis-cli -h "$REDIS_HOST" -p "$REDIS_PORT")
    if [[ -n "$REDIS_USER" ]]; then
        cmd+=(--user "$REDIS_USER")
    fi

    if [[ -n "$REDIS_PASSWORD" ]]; then
        REDISCLI_AUTH="$REDIS_PASSWORD" "${cmd[@]}"
    else
        "${cmd[@]}"
    fi
}

has_redis_error_output() {
    local output="$1"
    grep -Eq "$REDIS_ERROR_PATTERN" <<<"$output"
}

verify_redis_connection() {
    local ping_output
    if ! ping_output="$(printf 'PING\n' | run_redis_cli 2>&1)"; then
        die "Redis connection failed: ${ping_output}" 1
    fi
    if has_redis_error_output "$ping_output" || [[ "$(printf '%s\n' "$ping_output" | tr -d '\r' | tail -n 1)" != "PONG" ]]; then
        die "Redis PING check failed: ${ping_output}" 1
    fi
}

check_dependencies() {
    if [[ "$DRY_RUN" == "true" ]]; then
        return
    fi

    if [[ "$USE_DOCKER" == "true" ]]; then
        command -v docker >/dev/null 2>&1 || die "Command 'docker' is required when using --docker." 127
        resolve_docker_redis_target
    else
        command -v redis-cli >/dev/null 2>&1 || die "Command 'redis-cli' is not installed locally. Use --docker or install redis-cli." 127
    fi
}

execute_seeding() {
    if [[ "$DRY_RUN" == "true" ]]; then
        generate_all_commands
        return
    fi

    if [[ "$USE_DOCKER" == "true" ]]; then
        log_info "Connecting to Redis via Docker (target=${DOCKER_TARGET_TYPE}, ref=${DOCKER_TARGET_REF})..."
    else
        log_info "Connecting to Redis (host=${REDIS_HOST}, port=${REDIS_PORT})..."
    fi

    verify_redis_connection

    local cli_output
    if ! cli_output="$(generate_all_commands | run_redis_cli 2>&1)"; then
        die "Redis command execution failed: ${cli_output}" 1
    fi
    if has_redis_error_output "$cli_output"; then
        local first_error
        first_error="$(printf '%s\n' "$cli_output" | grep -E '^\(error\)|^(ERR|NOAUTH|READONLY|WRONGTYPE|WRONGPASS) ' | first_line)"
        die "Redis returned an error during seeding: ${first_error}" 1
    fi

    log_info "Redis commands executed successfully."
    print_database_summary
}

print_database_summary() {
    if [[ "$DRY_RUN" == "true" ]] || [[ "$RESET_ONLY" == "true" ]]; then
        return
    fi

    echo ""
    log_info "=== Redis Seeding Summary ==="
    local db
    for db in 0 1 2; do
        local summary_output
        if ! summary_output="$(printf "SELECT %d\nDBSIZE\n" "$db" | run_redis_cli 2>&1)"; then
            die "Failed to query DBSIZE for DB ${db}: ${summary_output}" 1
        fi
        if has_redis_error_output "$summary_output"; then
            die "Redis error querying DBSIZE for DB ${db}: ${summary_output}" 1
        fi
        local count
        count="$(printf '%s\n' "$summary_output" | tail -n 1 | tr -d '\r')"
        if ! [[ "$count" =~ ^[0-9]+$ ]]; then
            die "Unexpected DBSIZE response for DB ${db}: ${count}" 1
        fi
        echo "   DB ${db}: ${count} keys"
    done
    echo ""
    log_info "Ready to explore in RediBoard Key Browser!"
}

main() {
    parse_args "$@"
    validate_inputs
    check_dependencies
    execute_seeding
}

main "$@"
