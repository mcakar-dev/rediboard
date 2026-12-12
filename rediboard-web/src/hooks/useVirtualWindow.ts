import { type RefObject, useEffect, useState } from 'react'

const DEFAULT_OVERSCAN_ITEMS = 10
const FALLBACK_VIEWPORT_HEIGHT_PX = 600

export interface UseVirtualWindowOptions {
  itemCount: number
  threshold: number
  rowHeight: number
  overscan?: number
  enabled?: boolean
  scrollContainerRef?: RefObject<HTMLElement | null>
}

export interface VirtualWindowResult {
  isVirtualized: boolean
  startIndex: number
  endIndex: number
  topSpacerHeight: number
  bottomSpacerHeight: number
}

export function useVirtualWindow({
  itemCount,
  threshold,
  rowHeight,
  overscan = DEFAULT_OVERSCAN_ITEMS,
  enabled = true,
  scrollContainerRef,
}: UseVirtualWindowOptions): VirtualWindowResult {
  const isVirtualized = enabled && itemCount > threshold

  const [scrollState, setScrollState] = useState<{
    scrollTop: number
    viewportHeight: number
  }>({
    scrollTop: 0,
    viewportHeight: FALLBACK_VIEWPORT_HEIGHT_PX,
  })

  useEffect(() => {
    const container = scrollContainerRef?.current
    if (!isVirtualized || !container) {
      return undefined
    }

    let rafId: number | null = null

    const syncViewport = () => {
      const nextScrollTop = container.scrollTop
      const nextViewportHeight = container.clientHeight || FALLBACK_VIEWPORT_HEIGHT_PX
      setScrollState((previous) =>
        previous.scrollTop === nextScrollTop && previous.viewportHeight === nextViewportHeight
          ? previous
          : { scrollTop: nextScrollTop, viewportHeight: nextViewportHeight },
      )
    }

    const handleScroll = () => {
      if (rafId !== null) {
        return
      }
      rafId = globalThis.requestAnimationFrame(() => {
        rafId = null
        syncViewport()
      })
    }

    syncViewport()
    container.addEventListener('scroll', handleScroll, { passive: true })

    const resizeObserver =
      typeof ResizeObserver !== 'undefined' ? new ResizeObserver(syncViewport) : null
    resizeObserver?.observe(container)

    return () => {
      container.removeEventListener('scroll', handleScroll)
      resizeObserver?.disconnect()
      if (rafId !== null) {
        globalThis.cancelAnimationFrame(rafId)
      }
    }
  }, [isVirtualized, scrollContainerRef])

  if (!isVirtualized) {
    return {
      isVirtualized: false,
      startIndex: 0,
      endIndex: itemCount,
      topSpacerHeight: 0,
      bottomSpacerHeight: 0,
    }
  }

  const maxScrollTop = Math.max(0, itemCount * rowHeight - scrollState.viewportHeight)
  const clampedScrollTop = Math.min(Math.max(0, scrollState.scrollTop), maxScrollTop)
  const startIndex = Math.max(0, Math.floor(clampedScrollTop / rowHeight) - overscan)
  const endIndex = Math.min(
    itemCount,
    Math.ceil((clampedScrollTop + scrollState.viewportHeight) / rowHeight) + overscan,
  )

  return {
    isVirtualized: true,
    startIndex,
    endIndex,
    topSpacerHeight: startIndex * rowHeight,
    bottomSpacerHeight: (itemCount - endIndex) * rowHeight,
  }
}
