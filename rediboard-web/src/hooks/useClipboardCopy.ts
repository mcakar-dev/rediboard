import { useCallback } from 'react'
import { useUiStore } from '@/stores/uiStore'

export function useClipboardCopy() {
  const addToast = useUiStore((state) => state.addToast)

  return useCallback(
    async (text: string, successMessage: string, errorMessage: string) => {
      try {
        await navigator.clipboard.writeText(text)
        addToast(successMessage, 'info')
      } catch {
        addToast(errorMessage, 'error')
      }
    },
    [addToast],
  )
}
