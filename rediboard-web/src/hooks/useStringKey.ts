import { type InfiniteData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  createStringKey,
  deleteSingleKey,
  executeBulkKeyOperation,
  fetchStringKeyDetail,
  updateStringKey,
} from '@/api/keys'
import type {
  BulkKeyOperationPayload,
  CreateStringKeyPayload,
  KeyScanResponse,
  UpdateStringKeyPayload,
} from '@/api/types'

export interface UseStringKeyDetailOptions {
  instanceId: string | null
  database: number
  keyName: string | null
  force?: boolean
}

export function useStringKeyDetail({
  instanceId,
  database,
  keyName,
  force = false,
}: UseStringKeyDetailOptions) {
  return useQuery({
    queryKey: ['key-detail', instanceId, database, keyName, force],
    queryFn: ({ signal }) =>
      fetchStringKeyDetail(
        {
          instanceId: instanceId as string,
          database,
          name: keyName as string,
          force,
        },
        { signal },
      ),
    enabled: Boolean(instanceId && keyName),
    retry: false,
  })
}

export function useKeyMutations(instanceId: string | null, database: number) {
  const queryClient = useQueryClient()

  const invalidateKeyQueries = async (keyName?: string) => {
    await queryClient.invalidateQueries({ queryKey: ['keys', instanceId, database] })
    if (keyName) {
      await queryClient.invalidateQueries({
        queryKey: ['key-detail', instanceId, database, keyName],
      })
    }
  }

  const createMutation = useMutation({
    mutationFn: (payload: CreateStringKeyPayload) =>
      createStringKey(instanceId as string, database, payload),
    onSuccess: async (created) => {
      await invalidateKeyQueries(created.key)
    },
  })

  const updateMutation = useMutation({
    mutationFn: ({ name, payload }: { name: string; payload: UpdateStringKeyPayload }) =>
      updateStringKey(instanceId as string, database, name, payload),
    onSuccess: async (updated) => {
      queryClient.setQueriesData<InfiniteData<KeyScanResponse, string>>(
        { queryKey: ['keys', instanceId, database] },
        (previous) => {
          if (!previous) {
            return previous
          }
          return {
            ...previous,
            pages: previous.pages.map((page) => ({
              ...page,
              keys: page.keys.map((item) =>
                item.key === updated.key ? { ...item, ttl: updated.ttl } : item,
              ),
            })),
          }
        },
      )
      await queryClient.invalidateQueries({
        queryKey: ['key-detail', instanceId, database, updated.key],
      })
    },
  })

  const deleteMutation = useMutation({
    mutationFn: (name: string) => deleteSingleKey(instanceId as string, database, name),
    onSuccess: async (_data, name) => {
      queryClient.removeQueries({
        queryKey: ['key-detail', instanceId, database, name],
      })
      await queryClient.invalidateQueries({ queryKey: ['keys', instanceId, database] })
    },
  })

  const bulkMutation = useMutation({
    mutationFn: (payload: BulkKeyOperationPayload) =>
      executeBulkKeyOperation(instanceId as string, database, payload),
    onSuccess: async () => {
      await invalidateKeyQueries()
      await queryClient.invalidateQueries({
        queryKey: ['key-detail', instanceId, database],
      })
    },
  })

  return {
    createKey: createMutation,
    updateKey: updateMutation,
    deleteKey: deleteMutation,
    bulkOperation: bulkMutation,
  }
}
