import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { Sidebar } from './Sidebar'

const mockUseSystemConfig = vi.fn(() => ({
  data: { cliEnabled: true, version: '0.1.1' } as { cliEnabled: boolean; version: string } | undefined,
  isError: false,
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: () => mockUseSystemConfig(),
}))

function renderWithRouter(initialPath = '/instances') {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <Sidebar />
    </MemoryRouter>,
  )
}

describe('Sidebar', () => {
  beforeEach(() => {
    useUiStore.setState({ sidebarOpen: false })
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 2 })
  })

  it('givenSidebarWithActiveInstance_whenRendered_thenShowsInstancesAndDatabaseScopedLinks', () => {
    renderWithRouter()

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('href', '/instances')
    expect(screen.getByRole('link', { name: 'Key Browser' })).toHaveAttribute(
      'href',
      '/instances/local-redis/databases/2/keys',
    )
    expect(screen.getByRole('link', { name: 'CLI Console' })).toHaveAttribute(
      'href',
      '/instances/local-redis/databases/2/cli',
    )
    expect(screen.getByRole('link', { name: 'Dashboard' })).toHaveAttribute(
      'href',
      '/instances/local-redis/dashboard',
    )
    expect(screen.getByRole('link', { name: 'Saved Views' })).toHaveAttribute('href', '/views')
  })

  it('givenSidebarWithoutActiveInstance_whenRendered_thenLinksToFallbackRoutes', () => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })

    renderWithRouter()

    expect(screen.getByRole('link', { name: 'Key Browser' })).toHaveAttribute('href', '/keys')
    expect(screen.getByRole('link', { name: 'CLI Console' })).toHaveAttribute('href', '/cli')
    expect(screen.getByRole('link', { name: 'Dashboard' })).toHaveAttribute('href', '/dashboard')
  })

  it('givenCurrentRouteIsInstances_whenRendered_thenMarksInstancesLinkActive', () => {
    renderWithRouter('/instances')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveClass('bg-neutral-200')
    expect(screen.getByRole('link', { name: 'Key Browser' })).not.toHaveClass('bg-neutral-200')
  })

  it('givenSidebarIsClosed_whenRendered_thenTranslatesOffCanvasForMobile', () => {
    renderWithRouter()

    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toHaveClass('-translate-x-full')
  })

  it('givenSidebarIsOpen_whenRendered_thenTranslatesIntoViewAndShowsBackdrop', () => {
    useUiStore.setState({ sidebarOpen: true })

    renderWithRouter()

    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toHaveClass('translate-x-0')
    expect(document.querySelector('[aria-hidden="true"]')).toBeInTheDocument()
  })

  it('givenSidebarIsOpen_whenBackdropClicked_thenClosesSidebar', async () => {
    const user = userEvent.setup()
    useUiStore.setState({ sidebarOpen: true })
    renderWithRouter()

    await user.click(document.querySelector('[aria-hidden="true"]') as HTMLElement)

    expect(useUiStore.getState().sidebarOpen).toBe(false)
  })

  it('givenSidebarIsOpen_whenNavLinkClicked_thenClosesSidebar', async () => {
    const user = userEvent.setup()
    useUiStore.setState({ sidebarOpen: true })
    renderWithRouter()

    await user.click(screen.getByRole('link', { name: 'Instances' }))

    expect(useUiStore.getState().sidebarOpen).toBe(false)
  })

  it('givenSidebarIsClosed_whenNavLinkClicked_thenLeavesSidebarClosed', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.click(screen.getByRole('link', { name: 'Instances' }))

    expect(useUiStore.getState().sidebarOpen).toBe(false)
  })
})

describe('Sidebar CLI config gating', () => {
  it('givenCliDisabledInConfig_whenRendered_thenOmitsCliConsoleLink', () => {
    mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: false, version: '0.1.1' }, isError: false })
    try {
      render(
        <MemoryRouter>
          <Sidebar />
        </MemoryRouter>,
      )

      expect(screen.getByRole('link', { name: 'Instances' })).toBeInTheDocument()
      expect(screen.queryByRole('link', { name: 'CLI Console' })).not.toBeInTheDocument()
    } finally {
      mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: true, version: '0.1.1' }, isError: false })
    }
  })

  it('givenSystemConfigUndefined_whenRendered_thenShowsCliConsoleLinkByDefault', () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: false })
    try {
      render(
        <MemoryRouter>
          <Sidebar />
        </MemoryRouter>,
      )

      expect(screen.getByRole('link', { name: 'CLI Console' })).toBeInTheDocument()
    } finally {
      mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: true, version: '0.1.1' }, isError: false })
    }
  })

  it('givenConfigError_whenRendered_thenOmitsCliConsoleLink', () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: true })
    try {
      render(
        <MemoryRouter>
          <Sidebar />
        </MemoryRouter>,
      )

      expect(screen.getByRole('link', { name: 'Instances' })).toBeInTheDocument()
      expect(screen.queryByRole('link', { name: 'CLI Console' })).not.toBeInTheDocument()
    } finally {
      mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: true, version: '0.1.1' }, isError: false })
    }
  })
})
