import { type FormEvent, useState } from 'react'
import { DEFAULT_STREAM_END, DEFAULT_STREAM_START } from '@/api/keys'

export interface StreamRangeFormProps {
  onApplyRange: (start: string, end: string) => void
}

export function StreamRangeForm({ onApplyRange }: StreamRangeFormProps) {
  const [startInput, setStartInput] = useState(DEFAULT_STREAM_START)
  const [endInput, setEndInput] = useState(DEFAULT_STREAM_END)

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    onApplyRange(
      startInput.trim() || DEFAULT_STREAM_START,
      endInput.trim() || DEFAULT_STREAM_END,
    )
  }

  return (
    <form onSubmit={handleSubmit} className="flex items-center gap-1.5">
      <input
        type="text"
        aria-label="Stream range start ID"
        value={startInput}
        onChange={(event) => setStartInput(event.target.value)}
        placeholder="Start (-)"
        className="w-28 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
      />
      <input
        type="text"
        aria-label="Stream range end ID"
        value={endInput}
        onChange={(event) => setEndInput(event.target.value)}
        placeholder="End (+)"
        className="w-28 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
      />
      <button
        type="submit"
        className="rounded border border-neutral-300 px-2.5 py-1 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
      >
        Apply Range
      </button>
    </form>
  )
}

export interface StreamAddEntryFormProps {
  isMutating: boolean
  onAddEntry: (id: string, fields: Record<string, string>) => void
}

export function StreamAddEntryForm({ isMutating, onAddEntry }: StreamAddEntryFormProps) {
  const [entryIdInput, setEntryIdInput] = useState('*')
  const [fieldNameInput, setFieldNameInput] = useState('')
  const [fieldValueInput, setFieldValueInput] = useState('')

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmedField = fieldNameInput.trim()
    if (!trimmedField) {
      return
    }
    const resolvedId = entryIdInput.trim() || '*'
    onAddEntry(resolvedId, { [trimmedField]: fieldValueInput })
    setEntryIdInput('*')
    setFieldNameInput('')
    setFieldValueInput('')
  }

  return (
    <form
      onSubmit={handleSubmit}
      aria-label="Add stream entry form"
      className="grid shrink-0 grid-cols-1 gap-2 rounded border border-neutral-200 bg-neutral-50 p-2.5 sm:grid-cols-6 dark:border-neutral-800 dark:bg-neutral-950/40"
    >
      <input
        type="text"
        aria-label="Stream entry ID"
        value={entryIdInput}
        onChange={(event) => setEntryIdInput(event.target.value)}
        placeholder="ID (*)"
        className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
      />
      <input
        type="text"
        aria-label="Stream field name"
        value={fieldNameInput}
        onChange={(event) => setFieldNameInput(event.target.value)}
        placeholder="Field name"
        className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
      />
      <input
        type="text"
        aria-label="Stream field value"
        value={fieldValueInput}
        onChange={(event) => setFieldValueInput(event.target.value)}
        placeholder="Field value"
        className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
      />
      <button
        type="submit"
        disabled={!fieldNameInput.trim() || isMutating}
        className="rounded bg-neutral-900 px-2.5 py-1 font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
      >
        Add Entry
      </button>
    </form>
  )
}
