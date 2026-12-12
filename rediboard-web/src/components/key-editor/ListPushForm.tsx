import { type FormEvent, useState } from 'react'
import type { ListPushPosition } from '@/api/types'

export interface ListPushFormProps {
  isMutating: boolean
  onPushElement: (position: ListPushPosition, value: string) => void
}

export function ListPushForm({ isMutating, onPushElement }: ListPushFormProps) {
  const [pushPosition, setPushPosition] = useState<ListPushPosition>('TAIL')
  const [pushValueInput, setPushValueInput] = useState('')

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!pushValueInput.trim()) {
      return
    }
    onPushElement(pushPosition, pushValueInput)
    setPushValueInput('')
  }

  return (
    <form
      onSubmit={handleSubmit}
      aria-label="Push list element form"
      className="grid shrink-0 grid-cols-1 gap-2 rounded border border-neutral-200 bg-neutral-50 p-2.5 sm:grid-cols-5 dark:border-neutral-800 dark:bg-neutral-950/40"
    >
      <select
        aria-label="List push position"
        value={pushPosition}
        onChange={(event) => setPushPosition(event.target.value === 'HEAD' ? 'HEAD' : 'TAIL')}
        className="rounded border border-neutral-300 bg-white px-2 py-1 font-medium dark:border-neutral-700 dark:bg-neutral-900"
      >
        <option value="TAIL">TAIL (RPUSH)</option>
        <option value="HEAD">HEAD (LPUSH)</option>
      </select>
      <input
        type="text"
        aria-label="New list element value"
        value={pushValueInput}
        onChange={(event) => setPushValueInput(event.target.value)}
        placeholder="Element value"
        className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-3 dark:border-neutral-700 dark:bg-neutral-900"
      />
      <button
        type="submit"
        disabled={!pushValueInput.trim() || isMutating}
        className="rounded bg-neutral-900 px-2.5 py-1 font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
      >
        Push Element
      </button>
    </form>
  )
}
