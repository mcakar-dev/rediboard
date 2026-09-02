import { useQuery } from '@tanstack/react-query'
import { fetchInstances } from '@/api/instances'

export function useInstances() {
  return useQuery({
    queryKey: ['instances'],
    queryFn: fetchInstances,
  })
}
