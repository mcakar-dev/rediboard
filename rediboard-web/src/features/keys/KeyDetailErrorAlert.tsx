export interface KeyDetailErrorAlertProps {
  message: string
  onRetry: () => void
}

export function KeyDetailErrorAlert({ message, onRetry }: KeyDetailErrorAlertProps) {
  return (
    <div
      role="alert"
      className="space-y-2 rounded border border-red-200 bg-red-50 p-3 text-xs text-red-700 dark:border-red-800 dark:bg-red-950/40 dark:text-red-300"
    >
      <p>{message}</p>
      <button
        type="button"
        onClick={onRetry}
        className="rounded bg-red-600 px-2.5 py-1 font-medium text-white hover:bg-red-700"
      >
        Retry
      </button>
    </div>
  )
}
