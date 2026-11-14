import { apiPost, type ApiRequestOptions } from './client'
import type { CliCommandRequest, CliCommandResponse } from './types'

export function executeCliCommand(
  instanceId: string,
  database: number,
  payload: CliCommandRequest,
  options?: ApiRequestOptions,
): Promise<CliCommandResponse> {
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPost<CliCommandResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/cli`,
    { ...options, body: payload },
  )
}
