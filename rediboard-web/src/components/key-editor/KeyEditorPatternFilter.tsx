import { type FormEvent, useState } from 'react'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'

export interface KeyEditorPatternFilterProps {
  ariaLabel: string
  placeholder: string
  onApplyPattern: (pattern: string) => void
}

export function KeyEditorPatternFilter({
  ariaLabel,
  placeholder,
  onApplyPattern,
}: KeyEditorPatternFilterProps) {
  const [patternInput, setPatternInput] = useState(DEFAULT_SCAN_PATTERN)

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    onApplyPattern(patternInput.trim() || DEFAULT_SCAN_PATTERN)
  }

  return (
    <form onSubmit={handleSubmit} className="flex items-center gap-1.5">
      <input
        type="text"
        aria-label={ariaLabel}
        value={patternInput}
        onChange={(event) => setPatternInput(event.target.value)}
        placeholder={placeholder}
        className="w-36 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
      />
      <button
        type="submit"
        className="rounded border border-neutral-300 px-2.5 py-1 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
      >
        Filter
      </button>
    </form>
  )
}
