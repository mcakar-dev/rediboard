import { useEffect } from 'react'
import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react'
import { useUiStore, type Toast } from '@/stores/uiStore'

const VARIANT_STYLES: Record<string, string> = {
  info: 'border-blue-200 bg-white text-neutral-900 dark:border-blue-800/70 dark:bg-neutral-900 dark:text-neutral-100',
  success:
    'border-emerald-200 bg-white text-neutral-900 dark:border-emerald-800/70 dark:bg-neutral-900 dark:text-neutral-100',
  error:
    'border-red-200 bg-white text-neutral-900 dark:border-red-800/70 dark:bg-neutral-900 dark:text-neutral-100',
}

const VARIANT_ICON_STYLES: Record<string, string> = {
  info: 'text-blue-600 dark:text-blue-400',
  success: 'text-emerald-600 dark:text-emerald-400',
  error: 'text-red-600 dark:text-red-400',
}

const AUTO_DISMISS_MS = 5000

function ToastIcon({ variant }: { variant: string }) {
  const iconClassName = `h-4 w-4 shrink-0 ${VARIANT_ICON_STYLES[variant] ?? VARIANT_ICON_STYLES.info}`
  if (variant === 'success') {
    return <CheckCircle2 aria-hidden="true" className={iconClassName} />
  }
  if (variant === 'error') {
    return <AlertCircle aria-hidden="true" className={iconClassName} />
  }
  return <Info aria-hidden="true" className={iconClassName} />
}

function ToastItem({ toast, onDismiss }: { toast: Toast; onDismiss: (id: string) => void }) {
  useEffect(() => {
    const timer = window.setTimeout(() => onDismiss(toast.id), AUTO_DISMISS_MS)
    return () => window.clearTimeout(timer)
  }, [toast.id, onDismiss])

  const isError = toast.variant === 'error'

  return (
    <div
      role={isError ? 'alert' : 'status'}
      aria-live={isError ? 'assertive' : 'polite'}
      className={`flex max-w-sm items-center gap-2.5 rounded-lg border px-3.5 py-2.5 text-sm shadow-lg ${
        VARIANT_STYLES[toast.variant] ?? VARIANT_STYLES.info
      }`}
    >
      <ToastIcon variant={toast.variant} />
      <span className="min-w-0 flex-1 break-words text-xs font-medium">{toast.message}</span>
      <button
        type="button"
        onClick={() => onDismiss(toast.id)}
        aria-label="Dismiss notification"
        className="rounded p-0.5 text-neutral-400 transition-colors hover:bg-neutral-100 hover:text-neutral-700 dark:hover:bg-neutral-800 dark:hover:text-neutral-200"
      >
        <X aria-hidden="true" className="h-3.5 w-3.5" />
      </button>
    </div>
  )
}

export function ToastContainer() {
  const toasts = useUiStore((state) => state.toasts)
  const removeToast = useUiStore((state) => state.removeToast)

  return (
    <div className="fixed right-4 bottom-10 z-50 flex flex-col gap-2">
      {toasts.map((toast) => (
        <ToastItem key={toast.id} toast={toast} onDismiss={removeToast} />
      ))}
    </div>
  )
}
