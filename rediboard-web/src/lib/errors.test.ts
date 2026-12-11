import { describe, expect, it } from 'vitest'
import { ApiError } from '@/api/client'
import { getErrorMessage, isNotFoundError, shouldRetryQuery } from './errors'

describe('errors helpers', () => {
  it('givenErrorValues_whenGetErrorMessageCalled_thenReturnsNonEmptyErrorMessageOrFallback', () => {
    expect(getErrorMessage(new Error('Specific failure'), 'Fallback')).toBe('Specific failure')
    expect(getErrorMessage(new ApiError('Key not found', 404), 'Fallback')).toBe('Key not found')
    expect(getErrorMessage(new Error('   '), 'Fallback')).toBe('Fallback')
    expect(getErrorMessage('raw string', 'Fallback')).toBe('Fallback')
    expect(getErrorMessage(null, 'Fallback')).toBe('Fallback')
  })

  it('givenErrors_whenIsNotFoundErrorCalled_thenReturnsTrueOnlyFor404ApiError', () => {
    expect(isNotFoundError(new ApiError('Not found', 404))).toBe(true)
    expect(isNotFoundError(new ApiError('Server error', 500))).toBe(false)
    expect(isNotFoundError(new Error('Network failed'))).toBe(false)
    expect(isNotFoundError(null)).toBe(false)
  })

  it('givenErrors_whenShouldRetryQueryCalled_thenSkips4xxAndRetriesTransientOnce', () => {
    expect(shouldRetryQuery(0, new ApiError('Not Found', 404))).toBe(false)
    expect(shouldRetryQuery(0, new ApiError('Bad Request', 400))).toBe(false)
    expect(shouldRetryQuery(0, new ApiError('Service Unavailable', 503))).toBe(true)
    expect(shouldRetryQuery(1, new ApiError('Service Unavailable', 503))).toBe(false)
    expect(shouldRetryQuery(0, new Error('Network error'))).toBe(true)
    expect(shouldRetryQuery(1, new Error('Network error'))).toBe(false)
  })
})
