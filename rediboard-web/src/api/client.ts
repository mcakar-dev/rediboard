const API_BASE_URL = '/api'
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
  return `Request to ${path} failed`
}

function buildRequestInit(method: string, options?: ApiRequestOptions): RequestInit {
  const init: RequestInit = {
    method,
    signal: options?.signal,
  }
  if (options?.body !== undefined) {
    init.headers = { 'Content-Type': JSON_CONTENT_TYPE }
    init.body = JSON.stringify(options.body)
  }
  return init
}

export async function apiGet<T>(path: string, options?: ApiRequestOptions): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    signal: options?.signal,
  })
  if (!response.ok) {
    const body = await readErrorBody(response)
    throw new ApiError(extractErrorMessage(body, path), response.status, body)
  }
  return (await response.json()) as T
}

export async function apiPost<T>(path: string, options?: ApiRequestOptions): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, buildRequestInit('POST', options))
  if (!response.ok) {
    const body = await readErrorBody(response)
    throw new ApiError(extractErrorMessage(body, path), response.status, body)
  }
  return (await response.json()) as T
}

export async function apiPut<T>(path: string, options?: ApiRequestOptions): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, buildRequestInit('PUT', options))
  if (!response.ok) {
    const body = await readErrorBody(response)
    throw new ApiError(extractErrorMessage(body, path), response.status, body)
  }
  return (await response.json()) as T
}

export async function apiDelete(path: string, options?: ApiRequestOptions): Promise<void> {
  const response = await fetch(`${API_BASE_URL}${path}`, buildRequestInit('DELETE', options))
  if (!response.ok) {
    const body = await readErrorBody(response)
    throw new ApiError(extractErrorMessage(body, path), response.status, body)
  }
}
