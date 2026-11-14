import { useMutation, useQueryClient } from '@tanstack/react-query'
import { executeCliCommand } from '@/api/cli'
import type { CliCommandRequest } from '@/api/types'
import { isReadOnlyCatalogCommand } from '@/features/cli/cliCatalog'

export function useExecuteCliCommand(instanceId: string, database: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: CliCommandRequest) => executeCliCommand(instanceId, database, payload),
    onSuccess: (_data, variables) => {
      if (!isReadOnlyCatalogCommand(variables.command)) {
        void queryClient.invalidateQueries({ queryKey: ['keys', instanceId, database] })
        void queryClient.invalidateQueries({ queryKey: ['key-detail', instanceId, database] })
      }
    },
  })
}
