import { useState } from 'react'
import type { InstanceSummary } from '@/api/types'

export interface TestConnectionButtonProps {
  instance: InstanceSummary
  onTestConnection: (instance: InstanceSummary) => Promise<void> | void
}

export function TestConnectionButton({ instance, onTestConnection }: TestConnectionButtonProps) {
  const [isTesting, setIsTesting] = useState(false)

  const handleClick = async () => {
    setIsTesting(true)
    try {
      await onTestConnection(instance)
    } catch {
      // Error feedback is handled by caller/toast; prevent unhandled rejection in event handler
    } finally {
      setIsTesting(false)
    }
  }

  return (
    <button
      type="button"
      aria-label={`Test connection for ${instance.name}`}
      disabled={isTesting}
      onClick={handleClick}
      className="rounded border border-neutral-300 px-2.5 py-1 text-xs font-medium text-neutral-700 hover:bg-neutral-50 disabled:cursor-not-allowed disabled:opacity-60 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
    >
      {isTesting ? 'Testing…' : 'Test Connection'}
    </button>
  )
}
