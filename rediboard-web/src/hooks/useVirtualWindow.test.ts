import { createRef } from 'react'
import { act, fireEvent, renderHook } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useVirtualWindow } from './useVirtualWindow'

describe('useVirtualWindow', () => {
  const originalResizeObserver = globalThis.ResizeObserver

  afterEach(() => {
    vi.useRealTimers()
    vi.stubGlobal('ResizeObserver', originalResizeObserver)
    vi.restoreAllMocks()
  })

  it('givenContainerWithResizeObserver_whenScrollingRapidlyAndResizing_thenCoalescesRafAndSyncsHeight', () => {
    vi.useFakeTimers()
    let observerCallback: (() => void) | null = null
    const observe = vi.fn()
    const disconnect = vi.fn()
    vi.stubGlobal(
      'ResizeObserver',
      class {
        constructor(callback: () => void) {
          observerCallback = callback
        }
        observe = observe
        disconnect = disconnect
      },
    )

    const container = document.createElement('div')
    let currentClientHeight = 300
    let currentScrollTop = 0
    Object.defineProperty(container, 'clientHeight', {
      configurable: true,
      get: () => currentClientHeight,
    })
    Object.defineProperty(container, 'scrollTop', {
      configurable: true,
      get: () => currentScrollTop,
    })
    const containerRef = createRef<HTMLDivElement>()
    containerRef.current = container

    const { result, unmount } = renderHook(() =>
      useVirtualWindow({
        itemCount: 200,
        threshold: 50,
        rowHeight: 30,
        overscan: 2,
        scrollContainerRef: containerRef,
      }),
    )

    expect(result.current.isVirtualized).toBe(true)
    expect(observe).toHaveBeenCalledWith(container)

    currentScrollTop = 900
    fireEvent.scroll(container)
    fireEvent.scroll(container)
    act(() => {
      vi.advanceTimersByTime(20)
    })
    expect(result.current.startIndex).toBe(28)

    fireEvent.scroll(container)
    act(() => {
      vi.advanceTimersByTime(20)
    })
    expect(result.current.startIndex).toBe(28)

    currentClientHeight = 600
    act(() => {
      observerCallback?.()
    })
    expect(result.current.endIndex).toBe(52)

    currentScrollTop = 1_200
    fireEvent.scroll(container)
    unmount()
    expect(disconnect).toHaveBeenCalled()
  })

  it('givenUndefinedResizeObserver_whenMounted_thenVirtualizesWithoutObserver', () => {
    vi.stubGlobal('ResizeObserver', undefined)
    const container = document.createElement('div')
    const containerRef = createRef<HTMLDivElement>()
    containerRef.current = container

    const { result } = renderHook(() =>
      useVirtualWindow({
        itemCount: 200,
        threshold: 50,
        rowHeight: 30,
        scrollContainerRef: containerRef,
      }),
    )

    expect(result.current.isVirtualized).toBe(true)
    expect(result.current.startIndex).toBe(0)
  })
})
