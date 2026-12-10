import type { MouseEvent } from 'react'

export function syncDialogOpenState(dialog: HTMLDialogElement | null, open: boolean) {
  if (!dialog) {
    return
  }
  if (open && !dialog.open) {
    dialog.showModal()
  } else if (!open && dialog.open) {
    dialog.close()
  }
}

export function isDialogBackdropClick(event: MouseEvent<HTMLDialogElement>): boolean {
  return event.target === event.currentTarget && event.detail !== 0
}
