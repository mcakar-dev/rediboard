import { expect, type APIRequestContext } from '@playwright/test'

interface InstanceSummary {
  id: string
  name: string
  status: string
}

export async function resolveFirstInstance(request: APIRequestContext): Promise<InstanceSummary> {
  const response = await request.get('/api/instances')
  expect(response.ok()).toBeTruthy()
  const instances = (await response.json()) as InstanceSummary[]
  expect(instances.length).toBeGreaterThan(0)
  return instances[0]!
}

export async function executeCli(
  request: APIRequestContext,
  instanceId: string,
  database: number,
  command: string,
  acknowledgeWarning = false,
): Promise<void> {
  const response = await request.post(
    `/api/instances/${encodeURIComponent(instanceId)}/databases/${database}/cli`,
    {
      data: { command, acknowledgeWarning },
    },
  )
  expect(response.ok(), `CLI setup failed for command: ${command}`).toBeTruthy()
}

export async function deleteKeys(
  request: APIRequestContext,
  instanceId: string,
  database: number,
  keys: string[],
): Promise<void> {
  if (keys.length === 0) {
    return
  }
  const response = await request.post(
    `/api/instances/${encodeURIComponent(instanceId)}/databases/${database}/keys/bulk`,
    {
      data: { operation: 'DELETE', keys },
    },
  )
  expect(response.ok()).toBeTruthy()
}

export function createUniquePrefix(scope: string): string {
  const uniqueSuffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`
  return `e2e:${scope}:${uniqueSuffix}`
}
