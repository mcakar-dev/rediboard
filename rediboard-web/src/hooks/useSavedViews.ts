import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { CreateSavedViewPayload } from '@/api/types'
import { createSavedView, deleteSavedView, fetchSavedViews } from '@/api/views'

export const SAVED_VIEWS_QUERY_KEY = ['saved-views'] as const

export function useSavedViews() {
  return useQuery({
    queryKey: SAVED_VIEWS_QUERY_KEY,
    queryFn: ({ signal }) => fetchSavedViews({ signal }),
  })
}

export function useSavedViewMutations() {
  const queryClient = useQueryClient()

  const invalidateViews = () =>
    queryClient.invalidateQueries({ queryKey: SAVED_VIEWS_QUERY_KEY })

  const createView = useMutation({
    mutationFn: (payload: CreateSavedViewPayload) => createSavedView(payload),
    onSuccess: invalidateViews,
  })

  const deleteView = useMutation({
    mutationFn: (viewId: string) => deleteSavedView(viewId),
    onSuccess: invalidateViews,
  })

  return { createView, deleteView }
}
