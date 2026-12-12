export const DEFAULT_REQUEST_TIMEOUT_MS = 30_000
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) || '/api'
const JSON_CONTENT_TYPE = 'application/json'

export class ApiError extends Error {
  readonly status: number
  readonly body?: unknown

  constructor(message: string, status: number, body?: unknown) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }
}

export interface ApiRequestOptions {
  signal?: AbortSignal
  body?: unknown
  timeoutMs?: number
}

export type ApiGetOptions = ApiRequestOptions

async function readErrorBody(response: Response): Promise<unknown> {
  let text: string
  try {
    text = await response.text()
  } catch {
    return undefined
  }
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

function extractErrorMessage(body: unknown, path: string): string {
  if (
    typeof body === 'object' &&
    body !== null &&
    'message' in body &&
    typeof (body as { message: unknown }).message === 'string'
  ) {
    return (body as { message: string }).message
  }
  const sanitizedPath = path.split('?')[0]
  return `Request to ${sanitizedPath} failed`
}

function buildRequestInit(
  method: string,
  signal: AbortSignal,
  options?: ApiRequestOptions,
): RequestInit {
  const headers: Record<string, string> = {
    Accept: JSON_CONTENT_TYPE,
  }
  const init: RequestInit = {
    method,
    signal,
    headers,
  }
  if (options?.body !== undefined) {
    headers['Content-Type'] = JSON_CONTENT_TYPE
    init.body = JSON.stringify(options.body)
  }
  return init
}

async function apiRequest<T>(
  method: string,
  path: string,
  options: ApiRequestOptions | undefined,
  expectBody: boolean,
): Promise<T> {
  const controller = new AbortController()
  const timeoutMs = options?.timeoutMs ?? DEFAULT_REQUEST_TIMEOUT_MS
  const callerSignal = options?.signal
  let onCallerAbort: (() => void) | undefined

  if (callerSignal) {
    if (callerSignal.aborted) {
      controller.abort()
    } else {
      onCallerAbort = () => controller.abort()
      callerSignal.addEventListener('abort', onCallerAbort, { once: true })
    }
  }

  const timerId = globalThis.setTimeout(() => controller.abort(), timeoutMs)
  try {
    const response = await fetch(
      `${API_BASE_URL}${path}`,
      buildRequestInit(method, controller.signal, options),
    )
    if (!response.ok) {
      const body = await readErrorBody(response)
      throw new ApiError(extractErrorMessage(body, path), response.status, body)
    }
    if (!expectBody || response.status === 204) {
      return undefined as T
    }
    try {
      return (await response.json()) as T
    } catch {
      throw new ApiError('Invalid JSON response from server', response.status)
    }
  } finally {
    globalThis.clearTimeout(timerId)
    if (callerSignal && onCallerAbort) {
      callerSignal.removeEventListener('abort', onCallerAbort)
    }
  }
}

export function apiGet<T>(path: string, options?: ApiRequestOptions): Promise<T> {
  return apiRequest<T>('GET', path, options, true)
}

export function apiPost<T>(path: string, options?: ApiRequestOptions): Promise<T> {
  return apiRequest<T>('POST', path, options, true)
}

export function apiPut<T>(path: string, options?: ApiRequestOptions): Promise<T> {
  return apiRequest<T>('PUT', path, options, true)
}

export function apiDelete(path: string, options?: ApiRequestOptions): Promise<void> {
  return apiRequest<void>('DELETE', path, options, false)
}
