export type JsonTransformResult =
  | { ok: true; value: string }
  | { ok: false; error: string }

export const INVALID_JSON_ERROR = 'Invalid JSON payload'

export function formatJsonString(raw: string): JsonTransformResult {
  try {
    const parsed = JSON.parse(raw)
    return { ok: true, value: JSON.stringify(parsed, null, 2) }
  } catch {
    return { ok: false, error: INVALID_JSON_ERROR }
  }
}

export function minifyJsonString(raw: string): JsonTransformResult {
  try {
    const parsed = JSON.parse(raw)
    return { ok: true, value: JSON.stringify(parsed) }
  } catch {
    return { ok: false, error: INVALID_JSON_ERROR }
  }
}
