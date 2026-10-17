import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { Header } from './Header'

describe('Header', () => {
  beforeEach(() => {
    useUiStore.setState({ theme: 'light', sidebarOpen: false })
  })

  it('givenHeader_whenRendered_thenShowsAppTitle', () => {
    render(<Header />)

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
  })

  it('givenHeader_whenRendered_thenStacksAboveMobileSidebarOverlayWithOpaqueBackground', () => {
    render(<Header />)

    const header = screen.getByRole('heading', { name: 'RediBoard' }).closest('header')
    expect(header).toHaveClass('relative', 'z-50', 'bg-white', 'dark:bg-neutral-900')
  })

  it('givenLightTheme_whenRendered_thenShowsMoonIconToSwitchToDark', () => {
    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('🌙')
  })

  it('givenDarkTheme_whenRendered_thenShowsSunIconToSwitchToLight', () => {
    useUiStore.setState({ theme: 'dark' })

    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('☀️')
  })

  it('givenThemeToggleButton_whenClicked_thenTogglesStoreTheme', async () => {
    const user = userEvent.setup()
    render(<Header />)

    await user.click(screen.getByRole('button', { name: 'Toggle theme' }))

    expect(useUiStore.getState().theme).toBe('dark')
  })

  it('givenSidebarIsClosed_whenRendered_thenToggleButtonReflectsCollapsedState', () => {
    render(<Header />)

    const toggle = screen.getByRole('button', { name: 'Toggle sidebar' })
    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    expect(toggle).toHaveAttribute('aria-controls', 'main-sidebar')
  })

  it('givenSidebarIsOpen_whenRendered_thenToggleButtonReflectsExpandedState', () => {
    useUiStore.setState({ sidebarOpen: true })

    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle sidebar' })).toHaveAttribute('aria-expanded', 'true')
  })

  it('givenSidebarToggleButton_whenClicked_thenTogglesSidebarState', async () => {
    const user = userEvent.setup()
    render(<Header />)

    await user.click(screen.getByRole('button', { name: 'Toggle sidebar' }))

    expect(useUiStore.getState().sidebarOpen).toBe(true)
  })
})
