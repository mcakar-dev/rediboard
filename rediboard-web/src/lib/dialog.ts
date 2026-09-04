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

export function isClickOutsideDialog(dialog: HTMLDialogElement | null, clientX: number, clientY: number): boolean {
  if (!dialog) {
    return false
  }
  const rect = dialog.getBoundingClientRect()
  const clickedInsideDialog =
    rect.top <= clientY && clientY <= rect.top + rect.height && rect.left <= clientX && clientX <= rect.left + rect.width
  return !clickedInsideDialog
}
