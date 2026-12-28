export interface LoadingStateProps {
  message: string
  className?: string
}

export function LoadingState({ message, className = '' }: LoadingStateProps) {
  return (
    <div
      role="status"
      aria-live="polite"
      className={`flex items-center justify-center gap-2.5 py-10 text-sm text-neutral-500 dark:text-neutral-400 ${className}`.trim()}
    >
      <span
        aria-hidden="true"
        className="h-4 w-4 animate-spin rounded-full border-2 border-neutral-300 border-t-red-600 dark:border-neutral-700 dark:border-t-red-400"
      />
      <span>{message}</span>
    </div>
  )
}
