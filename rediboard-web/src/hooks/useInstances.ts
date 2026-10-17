import { useQuery } from '@tanstack/react-query'
import { fetchInstances } from '@/api/instances'

export const DEFAULT_REFETCH_INTERVAL_MS = 10_000

export function useInstances(refetchInterval: number = DEFAULT_REFETCH_INTERVAL_MS) {
  return useQuery({
    queryKey: ['instances'],
    queryFn: ({ signal }) => fetchInstances({ signal }),
    refetchInterval,
  })
}
