import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { CommandPalette } from './CommandPalette'

const mockUseSystemConfig = vi.fn(() => ({
  data: { cliEnabled: true, version: '0.2.0' } as
    | { cliEnabled: boolean; version: string }
    | undefined,
  isError: false,
}))

const mockUseInstances = vi.fn(() => ({
  data: undefined as InstanceSummary[] | undefined,
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: () => mockUseSystemConfig(),
}))

vi.mock('@/hooks/useInstances', () => ({
  useInstances: () => mockUseInstances(),
}))

const SAMPLE_INSTANCES: InstanceSummary[] = [
  {
    id: 'local-redis',
    name: 'Local Redis',
    host: 'localhost',
    port: 6379,
    status: 'CONNECTED',
    mode: 'STANDALONE',
    readOnly: false,
  },
  {
    id: 'staging-redis',
    name: 'Staging Redis',
    host: 'staging.local',
    port: 6380,
    status: 'ERROR',
    mode: 'STANDALONE',
    readOnly: true,
  },
]

function LocationDisplay() {
  const location = useLocation()
  return <div data-testid="location">{location.pathname}</div>
}

function renderWithRouter(initialPath = '/') {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <Routes>
        <Route
          path="*"
          element={
            <>
              <CommandPalette />
              <LocationDisplay />
            </>
          }
        />
      </Routes>
    </MemoryRouter>,
  )
}

describe('CommandPalette', () => {
  beforeEach(() => {
    useUiStore.setState({ theme: 'light', commandPaletteOpen: false, toasts: [] })
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    mockUseInstances.mockReturnValue({ data: undefined })
    mockUseSystemConfig.mockReturnValue({
      data: { cliEnabled: true, version: '0.2.0' },
      isError: false,
    })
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

    expect(screen.getByRole('option', { name: 'Go to Key Browser' })).toHaveAttribute(
      'aria-selected',
      'true',
    )
  })

  it('givenLastCommandSelected_whenArrowDownPressed_thenSelectionWrapsToFirst', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowDown}{ArrowDown}{ArrowDown}{ArrowDown}{ArrowDown}{ArrowDown}')

    expect(screen.getByRole('option', { name: 'Go to Instances' })).toHaveAttribute(
      'aria-selected',
      'true',
    )
  })

  it('givenFirstCommandSelected_whenArrowUpPressed_thenSelectionWrapsToLast', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.keyboard('{ArrowUp}')

    expect(screen.getByRole('option', { name: 'Toggle dark/light theme' })).toHaveAttribute(
      'aria-selected',
      'true',
    )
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

  it('givenPaletteCloses_whenReopens_thenFocusReturnsToInputAndPreviouslyFocusedElementRegainsFocus', async () => {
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

  it('givenTabNavigationInPalette_whenAtEdgesOrMiddle_thenTrapsFocusCorrectly', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    const dialog = screen.getByRole('dialog', { name: 'Command palette' })

    screen.getByRole('button', { name: 'Toggle dark/light theme' }).focus()
    fireEvent.keyDown(dialog, { key: 'Tab' })
    expect(screen.getByLabelText('Command search')).toHaveFocus()

    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true })
    expect(screen.getByRole('button', { name: 'Toggle dark/light theme' })).toHaveFocus()

    screen.getByRole('button', { name: 'Go to Instances' }).focus()
    fireEvent.keyDown(dialog, { key: 'Tab' })
    expect(screen.getByLabelText('Command search')).not.toHaveFocus()

    screen.getByRole('button', { name: 'Go to Instances' }).focus()
    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true })
    expect(screen.getByRole('button', { name: 'Toggle dark/light theme' })).not.toHaveFocus()

    vi.spyOn(dialog, 'querySelectorAll').mockReturnValue(
      document.querySelectorAll('.does-not-exist'),
    )
    expect(() => fireEvent.keyDown(dialog, { key: 'Tab' })).not.toThrow()
  })

  it('givenPaletteIsOpen_whenBackdropClicked_thenCloses', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')

    await user.click(
      screen.getByRole('dialog', { name: 'Command palette' }).parentElement as HTMLElement,
    )

    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()
  })

  it('givenTypedQueryClosedViaBackdrop_whenReopenedViaStore_thenResetsSearchQuery', async () => {
    const user = userEvent.setup()
    renderWithRouter()
    await user.keyboard('{Control>}k{/Control}')
    await user.type(screen.getByLabelText('Command search'), 'theme')

    await user.click(
      screen.getByRole('dialog', { name: 'Command palette' }).parentElement as HTMLElement,
    )
    expect(screen.queryByRole('dialog', { name: 'Command palette' })).not.toBeInTheDocument()

    useUiStore.getState().setCommandPaletteOpen(true)
    expect(await screen.findByLabelText('Command search')).toHaveValue('')
  })

  it('givenToggleThemeAndNavigationCommands_whenClicked_thenExecutesAndCloses', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Toggle dark/light theme'))
    expect(useUiStore.getState().theme).toBe('dark')

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Instances'))
    expect(screen.getByTestId('location')).toHaveTextContent('/instances')

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Key Browser'))
    expect(screen.getByTestId('location')).toHaveTextContent('/keys')

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Dashboard'))
    expect(screen.getByTestId('location')).toHaveTextContent('/dashboard')

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Saved Views'))
    expect(screen.getByTestId('location')).toHaveTextContent('/views')

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to CLI Console'))
    expect(screen.getByTestId('location')).toHaveTextContent('/cli')

    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 2 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Key Browser'))
    expect(screen.getByTestId('location')).toHaveTextContent('/instances/local-redis/databases/2/keys')

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to CLI Console'))
    expect(screen.getByTestId('location')).toHaveTextContent('/instances/local-redis/databases/2/cli')

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Dashboard'))
    expect(screen.getByTestId('location')).toHaveTextContent('/instances/local-redis/dashboard')
  })

  it('givenConfiguredInstances_whenSearchingAndSelectingInstanceOrDb_thenSwitchesContext', async () => {
    const user = userEvent.setup()
    mockUseInstances.mockReturnValue({ data: SAMPLE_INSTANCES })
    renderWithRouter('/instances')

    await user.keyboard('{Control>}k{/Control}')
    await user.type(screen.getByLabelText('Command search'), 'staging.local')
    await user.click(screen.getByRole('button', { name: /Switch to Staging Redis/i }))
    expect(useInstanceStore.getState().activeInstanceId).toBe('staging-redis')
    expect(useUiStore.getState().toasts[0]?.message).toBe(
      'Switched active instance to Staging Redis',
    )

    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByRole('button', { name: 'Switch to DB 3' }))
    expect(useInstanceStore.getState().activeDatabase).toBe(3)
    expect(screen.getByTestId('location')).toHaveTextContent('/instances')

    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Key Browser'))
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByRole('button', { name: /Switch to Staging Redis/i }))
    expect(screen.getByTestId('location')).toHaveTextContent(
      '/instances/staging-redis/databases/0/keys',
    )

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByRole('button', { name: 'Switch to DB 4' }))
    expect(screen.getByTestId('location')).toHaveTextContent(
      '/instances/staging-redis/databases/4/keys',
    )

    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByText('Go to Dashboard'))
    await user.keyboard('{Control>}k{/Control}')
    await user.click(screen.getByRole('button', { name: 'Switch to DB 5' }))
    expect(screen.getByTestId('location')).toHaveTextContent('/instances/staging-redis/dashboard')
  })
})

describe('CommandPalette CLI config gating', () => {
  beforeEach(() => {
    useUiStore.setState({ commandPaletteOpen: false })
    mockUseInstances.mockReturnValue({ data: undefined })
  })

  it('givenCliDisabledInConfig_whenPaletteOpened_thenOmitsGoToCliConsoleCommand', async () => {
    mockUseSystemConfig.mockReturnValue({
      data: { cliEnabled: false, version: '0.2.0' },
      isError: false,
    })
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Control>}k{/Control}')

    expect(screen.getByText('Go to Instances')).toBeInTheDocument()
    expect(screen.queryByText('Go to CLI Console')).not.toBeInTheDocument()
  })

  it('givenSystemConfigUndefined_whenPaletteOpened_thenIncludesGoToCliConsoleCommand', async () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: false })
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Control>}k{/Control}')

    expect(screen.getByText('Go to CLI Console')).toBeInTheDocument()
  })

  it('givenConfigError_whenPaletteOpened_thenOmitsGoToCliConsoleCommand', async () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: true })
    const user = userEvent.setup()
    renderWithRouter()

    await user.keyboard('{Control>}k{/Control}')

    expect(screen.getByText('Go to Instances')).toBeInTheDocument()
    expect(screen.queryByText('Go to CLI Console')).not.toBeInTheDocument()
  })
})
