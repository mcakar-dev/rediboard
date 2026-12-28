import { type FormEvent, useEffect, useId, useRef, useState } from 'react'
import type { RedisDataType } from '@/api/types'
import { isDialogBackdropClick, syncDialogOpenState } from '@/lib/dialog'

export interface SaveViewModalProps {
  open: boolean
  isSubmitting?: boolean
  instanceId: string
  database: number
  pattern: string
  excludePattern?: string
  type?: RedisDataType
  onClose: () => void
  onSave: (viewName: string) => void
}

export function SaveViewModal({
  open,
  isSubmitting = false,
  instanceId,
  database,
  pattern,
  excludePattern,
  type,
  onClose,
  onSave,
}: SaveViewModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  const [viewName, setViewName] = useState('')
  const [validationError, setValidationError] = useState<string | null>(null)

  useEffect(() => {
    syncDialogOpenState(dialogRef.current, open)
  }, [open])

  const resetForm = () => {
    setViewName('')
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
    const trimmedName = viewName.trim()
    if (!trimmedName) {
      setValidationError('View name is required.')
      return
    }
    setValidationError(null)
    onSave(trimmedName)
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
          Save Filter View
        </h2>
        <form onSubmit={handleSubmit} className="mt-4 space-y-3 text-xs">
        {validationError && (
          <p role="alert" className="font-medium text-red-600 dark:text-red-400">
            {validationError}
          </p>
        )}

        <div className="space-y-1">
          <label htmlFor="save-view-name" className="block font-medium">
            View Name
          </label>
          <input
            id="save-view-name"
            type="text"
            value={viewName}
            onChange={(event) => setViewName(event.target.value)}
            placeholder="e.g. Active Sessions"
            className="w-full rounded border border-neutral-300 bg-white px-2.5 py-1.5 dark:border-neutral-700 dark:bg-neutral-900"
          />
        </div>

        <div className="rounded border border-neutral-200 bg-neutral-50 p-3 text-neutral-600 dark:border-neutral-700 dark:bg-neutral-900/60 dark:text-neutral-300">
          <p className="font-medium text-neutral-900 dark:text-neutral-100">Preset Summary</p>
          <p className="mt-1 font-mono">
            Instance: {instanceId} · DB{database}
          </p>
          <p className="font-mono">Include: {pattern}</p>
          <p className="font-mono">Exclude: {excludePattern || 'None'}</p>
          <p className="font-mono">Type: {type ?? 'All'}</p>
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
            Save View
          </button>
        </div>
        </form>
      </div>
    </dialog>
  )
}
