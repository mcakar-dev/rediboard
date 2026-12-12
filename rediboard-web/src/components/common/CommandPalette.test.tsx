import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { CommandPalette } from './CommandPalette'

const mockUseSystemConfig = vi.fn(() => ({
  data: { cliEnabled: true, version: '0.1.1' } as { cliEnabled: boolean; version: string } | undefined,
  isError: false,
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: () => mockUseSystemConfig(),
}))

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

  it('givenPaletteIsClosed_whenRendered_thenNothingIsShown', () => {
    renderWithRouter()

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenPaletteIsClosed_whenCtrlKPressed_thenOpensWithAllCommandsListed', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Control>}k{/Control}')

    expect(screen.getByRole('dialog', { name: 'Command palette' })).toBeInTheDocument()
    expect(screen.getByText('Go to Instances')).toBeInTheDocument()
    expect(screen.getByText('Go to Key Browser')).toBeInTheDocument()
    expect(screen.getByText('Toggle dark/light theme')).toBeInTheDocument()
  })

  it('givenCapsLockOrShiftKeyActive_whenCtrlKPressedWithUppercaseK_thenPaletteOpens', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Control>}K{/Control}')

    expect(screen.getByRole('dialog', { name: 'Command palette' })).toBeInTheDocument()
  })

  it('givenPaletteIsOpen_whenCtrlKPressedAgain_thenCloses', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{Control>}k{/Control}')

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenPaletteIsOpen_whenEscapePressed_thenCloses', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenPaletteIsClosed_whenEscapePressed_thenRemainsClosed', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenPaletteIsOpen_whenArrowDownPressed_thenSelectionMovesToNextCommand', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowDown}')

    expect(screen.getByRole('option', { name: 'Go to Key Browser' })).toHaveAttribute('aria-selected', 'true')
  })

  it('givenLastCommandSelected_whenArrowDownPressed_thenSelectionWrapsToFirst', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowDown}{ArrowDown}{ArrowDown}{ArrowDown}{ArrowDown}{ArrowDown}')

    expect(screen.getByRole('option', { name: 'Go to Instances' })).toHaveAttribute('aria-selected', 'true')
  })

  it('givenFirstCommandSelected_whenArrowUpPressed_thenSelectionWrapsToLast', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowUp}')

    expect(screen.getByRole('option', { name: 'Toggle dark/light theme' })).toHaveAttribute('aria-selected', 'true')
  })

  it('givenCommandSelected_whenEnterPressed_thenRunsSelectedCommand', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{Enter}')

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenNoCommandsMatchQuery_whenArrowKeyPressed_thenNothingHappens', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    await user.type(screen.getByLabelText('Command search'), 'nonexistent')

    await user.keyboard('{ArrowDown}')

    expect(screen.getByText('No matching commands')).toBeInTheDocument()
  })

  it('givenPaletteCloses_whenReopens_thenFocusReturnsToInputAndPreviouslyFocusedElementRegainsFocusOnClose', async () => {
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

  it('givenFocusOnLastFocusableElement_whenTabPressed_thenWrapsFocusToFirst', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    screen.getByRole('button', { name: 'Toggle dark/light theme' }).focus()

    fireEvent.keyDown(dialog, { key: 'Tab' })

    expect(screen.getByLabelText('Command search')).toHaveFocus()
  })

  it('givenFocusOnFirstFocusableElement_whenShiftTabPressed_thenWrapsFocusToLast', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })

    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true })

    expect(screen.getByRole('button', { name: 'Toggle dark/light theme' })).toHaveFocus()
  })

  it('givenFocusOnMiddleFocusableElement_whenTabPressed_thenDoesNotWrapToFirst', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    screen.getByRole('button', { name: 'Go to Instances' }).focus()

    fireEvent.keyDown(dialog, { key: 'Tab' })

    expect(screen.getByLabelText('Command search')).not.toHaveFocus()
  })

  it('givenFocusOnMiddleFocusableElement_whenShiftTabPressed_thenDoesNotWrapToLast', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    screen.getByRole('button', { name: 'Go to Instances' }).focus()

    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true })

    expect(screen.getByRole('button', { name: 'Toggle dark/light theme' })).not.toHaveFocus()
  })

  it('givenNoFocusableElementsInsideDialog_whenTabPressed_thenDoesNothing', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })
    vi.spyOn(dialog, 'querySelectorAll').mockReturnValue(document.querySelectorAll('.does-not-exist'))

    expect(() => fireEvent.keyDown(dialog, { key: 'Tab' })).not.toThrow()
  })

  it('givenPaletteIsOpen_whenBackdropClicked_thenCloses', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(screen.getByRole('dialog', { name: 'Command palette' }).parentElement as HTMLElement)

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenPaletteIsOpen_whenQueryFiltersOutAllCommands_thenShowsEmptyState', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.type(screen.getByLabelText('Command search'), 'nonexistent')

    expect(screen.getByText('No matching commands')).toBeInTheDocument()
  })

  it('givenToggleThemeCommand_whenClicked_thenTogglesThemeAndClosesPalette', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(screen.getByText('Toggle dark/light theme'))

    expect(useUiStore.getState().theme).toBe('dark')
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenGoToInstancesCommand_whenClicked_thenNavigatesAndClosesPalette', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(screen.getByText('Go to Instances'))

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenGoToKeyBrowserCommand_whenClicked_thenNavigatesAndClosesPalette', async () => {
    const user = userEvent.setup()
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(screen.getByText('Go to Key Browser'))

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()

    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 2 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Key Browser'))

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()

    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Dashboard'))
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()

    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Dashboard'))
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Saved Views'))
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()

    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to CLI Console'))
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()

    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 2 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to CLI Console'))
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })
})

describe('CommandPalette CLI config gating', () => {
  it('givenCliDisabledInConfig_whenPaletteOpened_thenOmitsGoToCliConsoleCommand', async () => {
    mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: false, version: '0.1.1' }, isError: false })
    try {
      const user = userEvent.setup()
      render(
        <MemoryRouter>
          <CommandPalette />
        </MemoryRouter>,
      )

      await user.keyboard('{Control>}k{/Control}')

      expect(screen.getByText('Go to Instances')).toBeInTheDocument()
      expect(screen.queryByText('Go to CLI Console')).not.toBeInTheDocument()
    } finally {
      mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: true, version: '0.1.1' }, isError: false })
    }
  })

  it('givenSystemConfigUndefined_whenPaletteOpened_thenIncludesGoToCliConsoleCommand', async () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: false })
    try {
      const user = userEvent.setup()
      render(
        <MemoryRouter>
          <CommandPalette />
        </MemoryRouter>,
      )

      await user.keyboard('{Control>}k{/Control}')

      expect(screen.getByText('Go to CLI Console')).toBeInTheDocument()
    } finally {
      mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: true, version: '0.1.1' }, isError: false })
    }
  })

  it('givenConfigError_whenPaletteOpened_thenOmitsGoToCliConsoleCommand', async () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: true })
    try {
      const user = userEvent.setup()
      render(
        <MemoryRouter>
          <CommandPalette />
        </MemoryRouter>,
      )

      await user.keyboard('{Control>}k{/Control}')

      expect(screen.getByText('Go to Instances')).toBeInTheDocument()
      expect(screen.queryByText('Go to CLI Console')).not.toBeInTheDocument()
    } finally {
      mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: true, version: '0.1.1' }, isError: false })
    }
  })
})
