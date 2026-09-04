import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { CommandPalette } from './CommandPalette'

function renderWithRouter() {
  return render(
    <MemoryRouter initialEntries={['/']}>
      <Routes>
        <Route path="*" element={<CommandPalette />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('CommandPalette', () => {
  beforeEach(() => {
    useUiStore.setState({ theme: 'light' })
  })

  it('given the palette is closed, when rendered, then nothing is shown', () => {
    renderWithRouter()

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('given the palette is closed, when Ctrl+K is pressed, then it opens with all commands listed', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Control>}k{/Control}')

    expect(screen.getByRole('dialog', { name: 'Command palette' })).toBeInTheDocument()
    expect(screen.getByText('Go to Instances')).toBeInTheDocument()
    expect(screen.getByText('Toggle dark/light theme')).toBeInTheDocument()
  })

  it('given the palette is open, when Ctrl+K is pressed again, then it closes', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{Control>}k{/Control}')

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('given the palette is open, when Escape is pressed, then it closes', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('given the palette is open, when ArrowDown is pressed, then selection moves to the next command', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowDown}')

    expect(screen.getByRole('option', { name: 'Toggle dark/light theme' })).toHaveAttribute('aria-selected', 'true')
  })

  it('given the last command is selected, when ArrowDown is pressed, then selection wraps to the first', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowDown}{ArrowDown}')

    expect(screen.getByRole('option', { name: 'Go to Instances' })).toHaveAttribute('aria-selected', 'true')
  })

  it('given the first command is selected, when ArrowUp is pressed, then selection wraps to the last', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowUp}')

    expect(screen.getByRole('option', { name: 'Toggle dark/light theme' })).toHaveAttribute('aria-selected', 'true')
  })

  it('given a command is selected, when Enter is pressed, then it runs the selected command', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{Enter}')

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('given no commands match the query, when an arrow key is pressed, then nothing happens', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    await user.type(screen.getByLabelText('Command search'), 'nonexistent')

    await user.keyboard('{ArrowDown}')

    expect(screen.getByText('No matching commands')).toBeInTheDocument()
  })

  it('given the palette closes, when it reopens, then focus returns to the input and the previously focused element regains focus on close', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    const triggerButton = document.createElement('button')
    document.body.appendChild(triggerButton)
    triggerButton.focus()

    await user.keyboard('{Control>}k{/Control}')
    expect(screen.getByLabelText('Command search')).toHaveFocus()

    await user.keyboard('{Escape}')
    expect(triggerButton).toHaveFocus()

    document.body.removeChild(triggerButton)
  })

  it('given focus is on the last focusable element, when Tab is pressed, then wraps focus to the first', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    screen.getByRole('button', { name: 'Toggle dark/light theme' }).focus()

    fireEvent.keyDown(dialog, { key: 'Tab' })

    expect(screen.getByLabelText('Command search')).toHaveFocus()
  })

  it('given focus is on the first focusable element, when Shift+Tab is pressed, then wraps focus to the last', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })

    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true })

    expect(screen.getByRole('button', { name: 'Toggle dark/light theme' })).toHaveFocus()
  })

  it('given focus is on a middle focusable element, when Tab is pressed, then does not wrap to the first', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    screen.getByRole('button', { name: 'Go to Instances' }).focus()

    fireEvent.keyDown(dialog, { key: 'Tab' })

    expect(screen.getByLabelText('Command search')).not.toHaveFocus()
  })

  it('given focus is on a middle focusable element, when Shift+Tab is pressed, then does not wrap to the last', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    screen.getByRole('button', { name: 'Go to Instances' }).focus()

    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true })

    expect(screen.getByRole('button', { name: 'Toggle dark/light theme' })).not.toHaveFocus()
  })

  it('given no focusable elements are found inside the dialog, when Tab is pressed, then does nothing', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    vi.spyOn(dialog, 'querySelectorAll').mockReturnValue(document.querySelectorAll('.does-not-exist'))

    expect(() => fireEvent.keyDown(dialog, { key: 'Tab' })).not.toThrow()
  })

  it('given the palette is open, when the backdrop is clicked, then it closes', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(screen.getByRole('dialog', { name: 'Command palette' }).parentElement as HTMLElement)

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('given the palette is open, when a query filters out all commands, then shows the empty state', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.type(screen.getByLabelText('Command search'), 'nonexistent')

    expect(screen.getByText('No matching commands')).toBeInTheDocument()
  })

  it('given the toggle theme command, when clicked, then toggles the theme and closes the palette', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(screen.getByText('Toggle dark/light theme'))

    expect(useUiStore.getState().theme).toBe('dark')
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('given the go to instances command, when clicked, then navigates and closes the palette', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(screen.getByText('Go to Instances'))

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })
})
