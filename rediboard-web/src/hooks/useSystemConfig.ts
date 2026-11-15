import { useQuery } from '@tanstack/react-query'
import { fetchSystemConfig } from '@/api/config'

export const SYSTEM_CONFIG_QUERY_KEY = ['system-config'] as const

export function useSystemConfig() {
  return useQuery({
    queryKey: SYSTEM_CONFIG_QUERY_KEY,
    queryFn: ({ signal }) => fetchSystemConfig({ signal }),
    staleTime: Number.POSITIVE_INFINITY,
  })
}
