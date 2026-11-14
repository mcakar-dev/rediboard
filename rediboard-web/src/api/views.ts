import { apiDelete, apiGet, apiPost, type ApiRequestOptions } from './client'
import type { CreateSavedViewPayload, SavedView } from './types'

export function fetchSavedViews(options?: ApiRequestOptions): Promise<SavedView[]> {
  return apiGet<SavedView[]>('/views', options)
}

export function createSavedView(
  payload: CreateSavedViewPayload,
  options?: ApiRequestOptions,
): Promise<SavedView> {
  return apiPost<SavedView>('/views', { ...options, body: payload })
}

export function deleteSavedView(viewId: string, options?: ApiRequestOptions): Promise<void> {
  return apiDelete(`/views/${encodeURIComponent(viewId)}`, options)
}
