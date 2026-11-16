import { useCallback, useMemo, useState } from 'react'
import type { KeySummary } from '@/api/types'

export interface KeyDetailSelection {
  summary: KeySummary
  isPinnedCreate: boolean
}

export interface UseKeyDetailSelectionOptions {
  keys: KeySummary[]
  isLoading: boolean
  isError: boolean
}

export function useKeyDetailSelection({
  keys,
  isLoading,
  isError,
}: UseKeyDetailSelectionOptions) {
  const [detailSelection, setDetailSelection] = useState<KeyDetailSelection | null>(null)

  const matchedKey = useMemo(
    () =>
      detailSelection
        ? keys.find((item) => item.key === detailSelection.summary.key) ?? null
        : null,
    [detailSelection, keys],
  )

  if (
    !isLoading &&
    !isError &&
    detailSelection !== null &&
    !detailSelection.isPinnedCreate &&
    matchedKey === null
  ) {
    setDetailSelection(null)
  }

  const activeKeyDetail = useMemo(() => {
    if (!detailSelection || isLoading || isError) {
      return null
    }
    if (matchedKey) {
      return matchedKey
    }
    return detailSelection.isPinnedCreate ? detailSelection.summary : null
  }, [detailSelection, isLoading, isError, matchedKey])

  const selectKeyFromList = useCallback((summary: KeySummary) => {
    setDetailSelection({ summary, isPinnedCreate: false })
  }, [])

  const pinCreatedKey = useCallback((summary: KeySummary) => {
    setDetailSelection({ summary, isPinnedCreate: true })
  }, [])

  const clearPinnedCreate = useCallback(() => {
    setDetailSelection((current) =>
      current && current.isPinnedCreate ? { ...current, isPinnedCreate: false } : current,
    )
  }, [])

  const closeDetail = useCallback(() => {
    setDetailSelection(null)
  }, [])

  const clearIfSelectedInSet = useCallback((deletedKeys: Set<string>) => {
    setDetailSelection((current) =>
      current && deletedKeys.has(current.summary.key) ? null : current,
    )
  }, [])

  return {
    activeKeyDetail,
    selectKeyFromList,
    pinCreatedKey,
    clearPinnedCreate,
    closeDetail,
    clearIfSelectedInSet,
  }
}
