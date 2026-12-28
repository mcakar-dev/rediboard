import { type FormEvent, useEffect, useId, useRef, useState } from 'react'
import { isDialogBackdropClick, syncDialogOpenState } from '@/lib/dialog'

export interface CreateKeyModalProps {
  open: boolean
  isSubmitting?: boolean
  onClose: () => void
  onCreate: (payload: { key: string; value: string; ttl?: number }) => void
}

export function CreateKeyModal({
  open,
  isSubmitting = false,
  onClose,
  onCreate,
}: CreateKeyModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  const [keyName, setKeyName] = useState('')
  const [keyValue, setKeyValue] = useState('')
  const [ttlInput, setTtlInput] = useState('')
  const [validationError, setValidationError] = useState<string | null>(null)

  useEffect(() => {
    syncDialogOpenState(dialogRef.current, open)
  }, [open])

  const resetForm = () => {
    setKeyName('')
    setKeyValue('')
    setTtlInput('')
    setValidationError(null)
  }

  const handleClose = () => {
    resetForm()
    onClose()
  }

  const handleDialogClick = (event: React.MouseEvent<HTMLDialogElement>) => {
    if (isDialogBackdropClick(event)) {
      handleClose()
    }
  }

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmedKey = keyName.trim()
    if (!trimmedKey) {
      setValidationError('Key name is required.')
      return
    }
    const trimmedTtl = ttlInput.trim()
    let parsedTtl: number | undefined
    if (trimmedTtl) {
      const numericTtl = Number(trimmedTtl)
      if (!Number.isInteger(numericTtl) || numericTtl <= 0) {
        setValidationError('TTL must be a positive integer in seconds.')
        return
      }
      parsedTtl = numericTtl
    }
    resetForm()
    onCreate({ key: trimmedKey, value: keyValue, ttl: parsedTtl })
  }

  return (
    <dialog
      ref={dialogRef}
      onCancel={(event) => {
        event.preventDefault()
        handleClose()
      }}
      onClick={handleDialogClick}
      aria-labelledby={titleId}
      className="m-auto w-full max-w-md rounded-xl border border-neutral-200 bg-white p-0 text-neutral-900 shadow-2xl backdrop:bg-black/50 backdrop:backdrop-blur-[2px] dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-100"
    >
      <div className="p-6">
        <h2 id={titleId} className="text-base font-semibold">
          Create String Key
        </h2>
        <form onSubmit={handleSubmit} className="mt-4 space-y-3 text-xs">
        {validationError && (
          <p role="alert" className="font-medium text-red-600 dark:text-red-400">
            {validationError}
          </p>
        )}

        <div className="space-y-1">
          <label htmlFor="create-key-name" className="block font-medium">
            Key Name
          </label>
          <input
            id="create-key-name"
            type="text"
            value={keyName}
            onChange={(event) => setKeyName(event.target.value)}
            placeholder="e.g. session:user:101"
            className="w-full rounded border border-neutral-300 bg-white px-2.5 py-1.5 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
        </div>

        <div className="space-y-1">
          <label htmlFor="create-key-ttl" className="block font-medium">
            TTL in seconds (optional)
          </label>
          <input
            id="create-key-ttl"
            type="number"
            value={ttlInput}
            onChange={(event) => setTtlInput(event.target.value)}
            placeholder="No expiration"
            className="w-full rounded border border-neutral-300 bg-white px-2.5 py-1.5 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
        </div>

        <div className="space-y-1">
          <label htmlFor="create-key-value" className="block font-medium">
            Value
          </label>
          <textarea
            id="create-key-value"
            rows={4}
            value={keyValue}
            onChange={(event) => setKeyValue(event.target.value)}
            placeholder="Enter string or JSON value"
            className="w-full rounded border border-neutral-300 bg-white p-2 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={handleClose}
            className="rounded px-3 py-1.5 font-medium hover:bg-neutral-100 dark:hover:bg-neutral-700"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={isSubmitting}
            className="rounded bg-neutral-900 px-3 py-1.5 font-medium text-white hover:bg-neutral-800 disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Create Key
          </button>
        </div>
        </form>
      </div>
    </dialog>
  )
}
