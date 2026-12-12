import { act, renderHook } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { useExpandableSet } from './useExpandableSet'

describe('useExpandableSet', () => {
  it('givenEmptySet_whenToggleCalledTwice_thenAddsAndRemovesItem', () => {
    const { result } = renderHook(() => useExpandableSet<string>())

    expect(result.current.has('alpha')).toBe(false)

    act(() => {
      result.current.toggle('alpha')
    })
    expect(result.current.has('alpha')).toBe(true)

    act(() => {
      result.current.toggle('alpha')
    })
    expect(result.current.has('alpha')).toBe(false)
  })
})
