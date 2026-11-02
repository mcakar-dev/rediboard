import { useState } from 'react'
import { formatJsonString, minifyJsonString } from '@/lib/json'
import { useUiStore } from '@/stores/uiStore'

export interface ValueInspectorProps {
  label: string
  value: string
}

export function ValueInspector({ label, value }: ValueInspectorProps) {
  const [transformed, setTransformed] = useState<{
    baseValue: string
    text: string
    error: string | null
  } | null>(null)
  const addToast = useUiStore((state) => state.addToast)

  const isCurrent = transformed?.baseValue === value
  const displayedText = isCurrent ? transformed.text : value
  const activeError = isCurrent ? transformed.error : null

  const handleFormatJson = () => {
    const result = formatJsonString(displayedText)
    if (result.ok) {
      setTransformed({ baseValue: value, text: result.value, error: null })
    } else {
      setTransformed({ baseValue: value, text: displayedText, error: result.error })
    }
  }

  const handleMinifyJson = () => {
    const result = minifyJsonString(displayedText)
    if (result.ok) {
      setTransformed({ baseValue: value, text: result.value, error: null })
    } else {
      setTransformed({ baseValue: value, text: displayedText, error: result.error })
    }
  }

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(displayedText)
      addToast('Copied inspected value to clipboard', 'info')
    } catch {
      addToast('Failed to copy value to clipboard', 'error')
    }
  }

  return (
    <div
      role="region"
      aria-label={`Inspect ${label}`}
      className="space-y-2 rounded border border-neutral-200 bg-white p-2.5 text-xs dark:border-neutral-800 dark:bg-neutral-900"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="min-w-0 max-w-xs truncate font-mono font-medium text-neutral-600 dark:text-neutral-400">
          {label}
        </span>
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            aria-label={`Format JSON for ${label}`}
            onClick={handleFormatJson}
            className="rounded border border-neutral-300 px-2 py-0.5 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Format JSON
          </button>
          <button
            type="button"
            aria-label={`Minify JSON for ${label}`}
            onClick={handleMinifyJson}
            className="rounded border border-neutral-300 px-2 py-0.5 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Minify JSON
          </button>
          <button
            type="button"
            aria-label={`Copy inspected ${label}`}
            onClick={() => void handleCopy()}
            className="rounded border border-neutral-300 px-2 py-0.5 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Copy
          </button>
        </div>
      </div>

      {activeError && (
        <p role="alert" className="text-xs font-medium text-red-600 dark:text-red-400">
          {activeError}
        </p>
      )}

      <pre
        aria-label={`Inspected value for ${label}`}
        className="max-h-56 overflow-auto whitespace-pre-wrap break-all rounded border border-neutral-200 bg-neutral-50 p-2 font-mono text-xs text-neutral-900 dark:border-neutral-800 dark:bg-neutral-950 dark:text-neutral-100"
      >
        {displayedText}
      </pre>
    </div>
  )
}
