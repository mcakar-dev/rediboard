const API_BASE_URL = '/api'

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
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: 'POST',
    signal: options?.signal,
  })
  if (!response.ok) {
    const body = await readErrorBody(response)
    throw new ApiError(extractErrorMessage(body, path), response.status, body)
  }
  return (await response.json()) as T
}
