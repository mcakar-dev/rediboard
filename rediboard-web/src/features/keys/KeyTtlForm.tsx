import { type FormEvent, useState } from 'react'

export interface KeyTtlFormProps {
  keyName: string
  displayedTtl: number
  onSetTtl: (ttlSeconds: number) => Promise<void>
  onRemoveTtl: () => Promise<void>
}

export function KeyTtlForm({
  keyName,
  displayedTtl,
  onSetTtl,
  onRemoveTtl,
}: KeyTtlFormProps) {
  const [ttlDraft, setTtlDraft] = useState<{
    key: string
    baseTtl: number
    value: string
  } | null>(null)
  const [ttlError, setTtlError] = useState<string | null>(null)

  const defaultTtlInput = displayedTtl > 0 ? String(displayedTtl) : ''
  const ttlInput =
    ttlDraft && ttlDraft.key === keyName && ttlDraft.baseTtl === displayedTtl
      ? ttlDraft.value
      : defaultTtlInput

  const handleApplyTtl = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const parsed = Number(ttlInput.trim())
    if (!Number.isInteger(parsed) || parsed <= 0) {
      setTtlError('TTL must be a positive integer (seconds).')
      return
    }
    setTtlError(null)
    await onSetTtl(parsed)
  }

  const handlePersist = async () => {
    setTtlError(null)
    await onRemoveTtl()
    setTtlDraft({ key: keyName, baseTtl: displayedTtl, value: '' })
  }

  return (
    <form
      onSubmit={(event) => void handleApplyTtl(event)}
      className="space-y-1.5 border-b pb-3 text-xs dark:border-neutral-800"
    >
      <div className="flex flex-wrap items-center gap-2">
        <label
          htmlFor="detail-ttl-input"
          className="font-medium text-neutral-700 dark:text-neutral-300"
        >
          TTL (s):
        </label>
        <input
          id="detail-ttl-input"
          type="number"
          value={ttlInput}
          onChange={(event) =>
            setTtlDraft({ key: keyName, baseTtl: displayedTtl, value: event.target.value })
          }
          placeholder="Seconds"
          className="w-28 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-800"
        />
        <button
          type="submit"
          className="rounded border border-neutral-300 px-2.5 py-1 font-medium hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
        >
          Set TTL
        </button>
        {displayedTtl > 0 && (
          <button
            type="button"
            onClick={() => void handlePersist()}
            className="rounded border border-neutral-300 px-2.5 py-1 font-medium hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
          >
            Persist (No Limit)
          </button>
        )}
      </div>
      {ttlError && (
        <p role="alert" className="font-medium text-red-600 dark:text-red-400">
          {ttlError}
        </p>
      )}
    </form>
  )
}
