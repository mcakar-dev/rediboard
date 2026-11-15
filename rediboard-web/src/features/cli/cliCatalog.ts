import { ApiError } from '@/api/client'

export interface CliCommandSpec {
  name: string
  syntax: string
  summary: string
  category: 'read' | 'write' | 'server'
}

export type CliCommandRisk = 'KEYS' | 'EXPENSIVE' | 'FLUSHDB'

const VALID_COMMAND_RISKS = new Set<string>(['KEYS', 'EXPENSIVE', 'FLUSHDB'])

export const MAX_CLI_HISTORY_ITEMS = 100
const HISTORY_STORAGE_PREFIX = 'rediboard:cli-history:'
const MAX_SUGGESTIONS = 8

export const CLI_COMMAND_CATALOG: readonly CliCommandSpec[] = [
  { name: 'PING', syntax: 'PING [message]', summary: 'Ping the Redis server', category: 'server' },
  { name: 'INFO', syntax: 'INFO [section]', summary: 'Get server information and statistics', category: 'server' },
  { name: 'DBSIZE', syntax: 'DBSIZE', summary: 'Return the number of keys in the selected database', category: 'server' },
  { name: 'SCAN', syntax: 'SCAN cursor [MATCH pattern] [COUNT count] [TYPE type]', summary: 'Incrementally iterate the keys space', category: 'read' },
  { name: 'GET', syntax: 'GET key', summary: 'Get the string value of a key', category: 'read' },
  { name: 'SET', syntax: 'SET key value [EX seconds] [PX milliseconds] [NX|XX]', summary: 'Set the string value of a key', category: 'write' },
  { name: 'MGET', syntax: 'MGET key [key ...]', summary: 'Get the values of all given keys', category: 'read' },
  { name: 'MSET', syntax: 'MSET key value [key value ...]', summary: 'Set multiple keys to multiple values', category: 'write' },
  { name: 'INCR', syntax: 'INCR key', summary: 'Increment the integer value of a key by one', category: 'write' },
  { name: 'DECR', syntax: 'DECR key', summary: 'Decrement the integer value of a key by one', category: 'write' },
  { name: 'DEL', syntax: 'DEL key [key ...]', summary: 'Delete one or more keys synchronously', category: 'write' },
  { name: 'UNLINK', syntax: 'UNLINK key [key ...]', summary: 'Delete one or more keys asynchronously', category: 'write' },
  { name: 'EXISTS', syntax: 'EXISTS key [key ...]', summary: 'Determine if one or more keys exist', category: 'read' },
  { name: 'TYPE', syntax: 'TYPE key', summary: 'Determine the data type stored at key', category: 'read' },
  { name: 'TTL', syntax: 'TTL key', summary: 'Get the remaining time to live in seconds', category: 'read' },
  { name: 'PTTL', syntax: 'PTTL key', summary: 'Get the remaining time to live in milliseconds', category: 'read' },
  { name: 'EXPIRE', syntax: 'EXPIRE key seconds [NX|XX|GT|LT]', summary: 'Set a key timeout in seconds', category: 'write' },
  { name: 'PERSIST', syntax: 'PERSIST key', summary: 'Remove the expiration from a key', category: 'write' },
  { name: 'HGET', syntax: 'HGET key field', summary: 'Get the value of a hash field', category: 'read' },
  { name: 'HSET', syntax: 'HSET key field value [field value ...]', summary: 'Set the string value of a hash field', category: 'write' },
  { name: 'HGETALL', syntax: 'HGETALL key', summary: 'Get all fields and values in a hash', category: 'read' },
  { name: 'HDEL', syntax: 'HDEL key field [field ...]', summary: 'Delete one or more hash fields', category: 'write' },
  { name: 'HSCAN', syntax: 'HSCAN key cursor [MATCH pattern] [COUNT count]', summary: 'Incrementally iterate hash fields', category: 'read' },
  { name: 'LPUSH', syntax: 'LPUSH key element [element ...]', summary: 'Prepend one or multiple elements to a list', category: 'write' },
  { name: 'RPUSH', syntax: 'RPUSH key element [element ...]', summary: 'Append one or multiple elements to a list', category: 'write' },
  { name: 'LPOP', syntax: 'LPOP key [count]', summary: 'Remove and return the first elements of a list', category: 'write' },
  { name: 'RPOP', syntax: 'RPOP key [count]', summary: 'Remove and return the last elements of a list', category: 'write' },
  { name: 'LRANGE', syntax: 'LRANGE key start stop', summary: 'Get a range of elements from a list', category: 'read' },
  { name: 'LLEN', syntax: 'LLEN key', summary: 'Get the length of a list', category: 'read' },
  { name: 'SADD', syntax: 'SADD key member [member ...]', summary: 'Add one or more members to a set', category: 'write' },
  { name: 'SREM', syntax: 'SREM key member [member ...]', summary: 'Remove one or more members from a set', category: 'write' },
  { name: 'SMEMBERS', syntax: 'SMEMBERS key', summary: 'Get all the members in a set', category: 'read' },
  { name: 'SCARD', syntax: 'SCARD key', summary: 'Get the number of members in a set', category: 'read' },
  { name: 'SSCAN', syntax: 'SSCAN key cursor [MATCH pattern] [COUNT count]', summary: 'Incrementally iterate set elements', category: 'read' },
  { name: 'ZADD', syntax: 'ZADD key [NX|XX] score member [score member ...]', summary: 'Add one or more members to a sorted set', category: 'write' },
  { name: 'ZREM', syntax: 'ZREM key member [member ...]', summary: 'Remove one or more members from a sorted set', category: 'write' },
  { name: 'ZRANGE', syntax: 'ZRANGE key start stop [WITHSCORES]', summary: 'Return a range of members in a sorted set', category: 'read' },
  { name: 'ZCARD', syntax: 'ZCARD key', summary: 'Get the number of members in a sorted set', category: 'read' },
  { name: 'ZSCAN', syntax: 'ZSCAN key cursor [MATCH pattern] [COUNT count]', summary: 'Incrementally iterate sorted set elements', category: 'read' },
  { name: 'XADD', syntax: 'XADD key * field value [field value ...]', summary: 'Append a new entry to a stream', category: 'write' },
  { name: 'XRANGE', syntax: 'XRANGE key start end [COUNT count]', summary: 'Return a range of entries in a stream', category: 'read' },
  { name: 'XLEN', syntax: 'XLEN key', summary: 'Return the number of entries in a stream', category: 'read' },
  { name: 'XDEL', syntax: 'XDEL key id [id ...]', summary: 'Remove the specified entries from a stream', category: 'write' },
  { name: 'KEYS', syntax: 'KEYS pattern', summary: 'Find all keys matching pattern (prefer SCAN)', category: 'read' },
  { name: 'FLUSHDB', syntax: 'FLUSHDB [ASYNC|SYNC]', summary: 'Remove all keys from the current database', category: 'write' },
]

export function extractFirstToken(rawInput: string): string {
  const trimmed = rawInput.trimStart()
  if (!trimmed) {
    return ''
  }
  const spaceIndex = trimmed.search(/\s/)
  const firstToken = spaceIndex === -1 ? trimmed : trimmed.slice(0, spaceIndex)
  return firstToken.replace(/^['"]+|['"]+$/g, '').toUpperCase()
}

export function filterCommandSuggestions(rawInput: string): CliCommandSpec[] {
  const trimmed = rawInput.trimStart()
  if (!trimmed || /\s/.test(trimmed)) {
    return []
  }
  const prefix = trimmed.toUpperCase()
  return CLI_COMMAND_CATALOG.filter((spec) => spec.name.startsWith(prefix)).slice(0, MAX_SUGGESTIONS)
}

export function findCommandSpec(rawInput: string): CliCommandSpec | null {
  const cmd = extractFirstToken(rawInput)
  if (!cmd) {
    return null
  }
  return CLI_COMMAND_CATALOG.find((spec) => spec.name === cmd) ?? null
}

export function isReadOnlyCatalogCommand(rawInput: string): boolean {
  const spec = findCommandSpec(rawInput)
  return spec !== null && (spec.category === 'read' || spec.category === 'server')
}

export function extractCommandRisk(err: unknown): CliCommandRisk | null {
  if (
    err instanceof ApiError &&
    typeof err.body === 'object' &&
    err.body !== null &&
    'commandRisk' in err.body
  ) {
    const risk = (err.body as { commandRisk: unknown }).commandRisk
    if (typeof risk === 'string' && VALID_COMMAND_RISKS.has(risk)) {
      return risk as CliCommandRisk
    }
  }
  return null
}

export function extractErrorCode(err: unknown): string {
  if (
    err instanceof ApiError &&
    typeof err.body === 'object' &&
    err.body !== null &&
    'error' in err.body &&
    typeof (err.body as { error: unknown }).error === 'string'
  ) {
    return (err.body as { error: string }).error
  }
  return 'EXECUTION_FAILED'
}

function getStorageKey(instanceId: string, database: number): string {
  return `${HISTORY_STORAGE_PREFIX}${instanceId}:${database}`
}

export function loadCliHistory(instanceId: string | null, database: number): string[] {
  if (!instanceId) {
    return []
  }
  try {
    const raw = window.sessionStorage.getItem(getStorageKey(instanceId, database))
    if (!raw) {
      return []
    }
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed.filter((item): item is string => typeof item === 'string').slice(0, MAX_CLI_HISTORY_ITEMS)
  } catch {
    return []
  }
}

export function appendCliHistory(
  instanceId: string | null,
  database: number,
  currentHistory: string[],
  command: string,
): string[] {
  const trimmed = command.trim()
  if (!trimmed) {
    return currentHistory
  }
  const deduplicated = currentHistory[0] === trimmed
    ? currentHistory
    : [trimmed, ...currentHistory].slice(0, MAX_CLI_HISTORY_ITEMS)
  if (instanceId) {
    try {
      window.sessionStorage.setItem(getStorageKey(instanceId, database), JSON.stringify(deduplicated))
    } catch {
      return deduplicated
    }
  }
  return deduplicated
}
