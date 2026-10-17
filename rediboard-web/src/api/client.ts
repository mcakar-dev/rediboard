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

export interface ApiGetOptions {
  signal?: AbortSignal
}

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

export async function apiGet<T>(path: string, options?: ApiGetOptions): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    signal: options?.signal,
  })
  if (!response.ok) {
    const body = await readErrorBody(response)
    const message =
      typeof body === 'object' && body !== null && 'message' in body && typeof (body as { message: unknown }).message === 'string'
        ? (body as { message: string }).message
        : `Request to ${path} failed`
    throw new ApiError(message, response.status, body)
  }
  return (await response.json()) as T
}
