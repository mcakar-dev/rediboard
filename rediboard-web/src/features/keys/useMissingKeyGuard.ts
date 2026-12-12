import { useEffect, useRef } from 'react'
import { isNotFoundError } from '@/lib/errors'
import { useUiStore } from '@/stores/uiStore'

export function useMissingKeyGuard(
  isError: boolean,
  error: unknown,
  keyName: string,
  onMissing: (keyName: string) => void,
): boolean {
  const addToast = useUiStore((state) => state.addToast)
  const isMissingKeyError = isError && isNotFoundError(error)
  const onMissingRef = useRef(onMissing)
  const handledKeyRef = useRef<string | null>(null)

  useEffect(() => {
    onMissingRef.current = onMissing
  }, [onMissing])

  useEffect(() => {
    if (!isMissingKeyError) {
      handledKeyRef.current = null
      return
    }
    if (handledKeyRef.current === keyName) {
      return
    }
    handledKeyRef.current = keyName
    addToast(`Key "${keyName}" no longer exists`, 'error')
    onMissingRef.current(keyName)
  }, [isMissingKeyError, keyName, addToast])

  return isMissingKeyError
}
