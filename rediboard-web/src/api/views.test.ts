import { describe, expect, it, vi } from 'vitest'
import * as client from './client'
import type { SavedView } from './types'
import { createSavedView, deleteSavedView, fetchSavedViews } from './views'

describe('views API', () => {
  it('givenSavedViewsEndpoints_whenCalled_thenInvokesApiGetPostAndDelete', async () => {
    const sampleView: SavedView = {
      id: 'active-sessions',
      name: 'Active Sessions',
      instanceId: 'local-redis',
      database: 0,
      pattern: 'session:*',
      excludePattern: 'session:*:expired',
      type: 'string',
      columns: ['key', 'type', 'ttl', 'size'],
    }

    const getSpy = vi.spyOn(client, 'apiGet').mockResolvedValueOnce([sampleView])
    const postSpy = vi.spyOn(client, 'apiPost').mockResolvedValueOnce(sampleView)
    const deleteSpy = vi.spyOn(client, 'apiDelete').mockResolvedValueOnce(undefined)

    const listResult = await fetchSavedViews()
    expect(listResult).toEqual([sampleView])
    expect(getSpy).toHaveBeenCalledWith('/views', undefined)

    const createdResult = await createSavedView({
      name: 'Active Sessions',
      instanceId: 'local-redis',
      database: 0,
      pattern: 'session:*',
      excludePattern: 'session:*:expired',
      type: 'string',
    })
    expect(createdResult).toEqual(sampleView)
    expect(postSpy).toHaveBeenCalledWith('/views', {
      body: {
        name: 'Active Sessions',
        instanceId: 'local-redis',
        database: 0,
        pattern: 'session:*',
        excludePattern: 'session:*:expired',
        type: 'string',
      },
    })

    await deleteSavedView('active/sessions')
    expect(deleteSpy).toHaveBeenCalledWith('/views/active%2Fsessions', undefined)
  })
})
