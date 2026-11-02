import { useState } from 'react'
import { formatBytes } from '@/features/keys/namespaceTree'
import { formatJsonString, minifyJsonString } from '@/lib/json'
import { useUiStore } from '@/stores/uiStore'

export interface StringEditorProps {
  keyName: string
  value: string | null
  valueTruncated: boolean
  sizeBytes: number
  memoryUsageBytes: number
  readOnly: boolean
  isSaving: boolean
  onSave: (newValue: string) => void
  onLoadFullValue: () => void
}

export function StringEditor({
  keyName,
  value,
  valueTruncated,
  sizeBytes,
  memoryUsageBytes,
  readOnly,
  isSaving,
  onSave,
  onLoadFullValue,
}: StringEditorProps) {
  const normalizedValue = value ?? ''
  const [draftOverride, setDraftOverride] = useState<{
    keyName: string
    baseValue: string
    text: string
  } | null>(null)
  const [jsonError, setJsonError] = useState<string | null>(null)
  const addToast = useUiStore((state) => state.addToast)

  const draft =
    draftOverride &&
    draftOverride.keyName === keyName &&
    draftOverride.baseValue === normalizedValue
      ? draftOverride.text
      : normalizedValue

  const updateDraft = (nextText: string) => {
    setDraftOverride({ keyName, baseValue: normalizedValue, text: nextText })
  }

  const handleFormatJson = () => {
    const result = formatJsonString(draft)
    if (result.ok) {
      updateDraft(result.value)
      setJsonError(null)
    } else {
      setJsonError(result.error)
    }
  }

  const handleMinifyJson = () => {
    const result = minifyJsonString(draft)
    if (result.ok) {
      updateDraft(result.value)
      setJsonError(null)
    } else {
      setJsonError(result.error)
    }
  }

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(draft)
      addToast('Copied key value to clipboard', 'info')
    } catch {
      addToast('Failed to copy value to clipboard', 'error')
    }
  }

  if (valueTruncated) {
    return (
      <div
        role="region"
        aria-label="Truncated string value notice"
        className="space-y-3 rounded border border-amber-300 bg-amber-50 p-4 text-xs dark:border-amber-700/60 dark:bg-amber-950/30"
      >
        <p className="font-medium text-amber-900 dark:text-amber-200">
          {`Value exceeds 1 MB safety threshold (${formatBytes(sizeBytes)}).`}
        </p>
        <button
          type="button"
          onClick={onLoadFullValue}
          className="rounded bg-amber-800 px-3 py-1.5 font-medium text-white hover:bg-amber-900 dark:bg-amber-600 dark:hover:bg-amber-500"
        >
          Load Full Value
        </button>
      </div>
    )
  }

  const isDirty = draft !== normalizedValue

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-2">
      <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 text-xs">
        <div className="flex items-center gap-2 text-neutral-600 dark:text-neutral-400">
          <span>{`Size: ${formatBytes(sizeBytes)}`}</span>
          <span>•</span>
          <span>{`Memory: ${formatBytes(memoryUsageBytes)}`}</span>
        </div>
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={handleFormatJson}
            className="rounded border border-neutral-300 px-2 py-1 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Format JSON
          </button>
          <button
            type="button"
            onClick={handleMinifyJson}
            className="rounded border border-neutral-300 px-2 py-1 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Minify JSON
          </button>
          <button
            type="button"
            onClick={() => void handleCopy()}
            className="rounded border border-neutral-300 px-2 py-1 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Copy
          </button>
        </div>
      </div>

      {jsonError && (
        <p role="alert" className="text-xs font-medium text-red-600 dark:text-red-400">
          {jsonError}
        </p>
      )}

      <textarea
        aria-label="String key value editor"
        rows={10}
        readOnly={readOnly}
        value={draft}
        onChange={(event) => {
          updateDraft(event.target.value)
          if (jsonError) {
            setJsonError(null)
          }
        }}
        className="min-h-40 w-full flex-1 rounded border border-neutral-300 bg-white p-2.5 font-mono text-xs text-neutral-900 read-only:bg-neutral-50 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-100 dark:read-only:bg-neutral-800/50"
      />

      {!readOnly && (
        <div className="flex shrink-0 justify-end">
          <button
            type="button"
            disabled={!isDirty || isSaving}
            onClick={() => onSave(draft)}
            className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            {isSaving ? 'Saving…' : 'Save Value'}
          </button>
        </div>
      )}
    </div>
  )
}
