import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { Sidebar } from './Sidebar'

const mockUseSystemConfig = vi.fn(() => ({
  data: { cliEnabled: true, version: '0.2.0' } as
    | { cliEnabled: boolean; version: string }
    | undefined,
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
    localStorage.clear()
    useUiStore.setState({ sidebarOpen: false, sidebarCollapsed: false })
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 2 })
    mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: true, version: '0.2.0' }, isError: false })
  })

  it('givenSidebarWithActiveInstance_whenRendered_thenShowsGroupedWorkspaceAndManageLinks', () => {
    renderWithRouter()

    expect(screen.getByText('Workspace')).toBeInTheDocument()
    expect(screen.getByText('Manage')).toBeInTheDocument()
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

  it('givenCurrentRouteIsInstances_whenRendered_thenMarksInstancesLinkActiveWithBrandAccent', () => {
    renderWithRouter('/instances')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveClass('bg-red-50')
    expect(screen.getByRole('link', { name: 'Key Browser' })).not.toHaveClass('bg-red-50')
  })

  it('givenDesktopCollapseButton_whenClicked_thenCollapsesAndExpandsSidebar', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    const collapseButton = screen.getByRole('button', { name: 'Collapse sidebar' })
    expect(collapseButton).toHaveAttribute('aria-expanded', 'true')

    await user.click(collapseButton)
    expect(useUiStore.getState().sidebarCollapsed).toBe(true)
    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toHaveClass('md:w-14')
    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('title', 'Instances')
    expect(screen.queryByText('Workspace')).not.toBeInTheDocument()

    const expandButton = screen.getByRole('button', { name: 'Expand sidebar' })
    expect(expandButton).toHaveAttribute('aria-expanded', 'false')
    await user.click(expandButton)
    expect(useUiStore.getState().sidebarCollapsed).toBe(false)
  })

  it('givenMobileSidebarStates_whenInteractingWithBackdropAndLinks_thenTogglesCorrectly', async () => {
    const user = userEvent.setup()
    useUiStore.setState({ sidebarOpen: false })
    const { rerender } = renderWithRouter()
    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toHaveClass('-translate-x-full')

    await user.click(screen.getByRole('link', { name: 'Instances' }))
    expect(useUiStore.getState().sidebarOpen).toBe(false)

    useUiStore.setState({ sidebarOpen: true })
    rerender(
      <MemoryRouter initialEntries={['/instances']}>
        <Sidebar />
      </MemoryRouter>,
    )
    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toHaveClass('translate-x-0')

    await user.click(screen.getByRole('link', { name: 'Instances' }))
    expect(useUiStore.getState().sidebarOpen).toBe(false)

    useUiStore.setState({ sidebarOpen: true })
    rerender(
      <MemoryRouter initialEntries={['/instances']}>
        <Sidebar />
      </MemoryRouter>,
    )
    await user.click(document.querySelector('div[aria-hidden="true"]') as HTMLElement)
    expect(useUiStore.getState().sidebarOpen).toBe(false)
  })
})

describe('Sidebar CLI config gating', () => {
  it('givenCliDisabledInConfig_whenRendered_thenOmitsCliConsoleLink', () => {
    mockUseSystemConfig.mockReturnValue({ data: { cliEnabled: false, version: '0.2.0' }, isError: false })
    renderWithRouter()

    expect(screen.getByRole('link', { name: 'Instances' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'CLI Console' })).not.toBeInTheDocument()
  })

  it('givenSystemConfigUndefined_whenRendered_thenShowsCliConsoleLinkByDefault', () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: false })
    renderWithRouter()

    expect(screen.getByRole('link', { name: 'CLI Console' })).toBeInTheDocument()
  })

  it('givenConfigError_whenRendered_thenOmitsCliConsoleLink', () => {
    mockUseSystemConfig.mockReturnValue({ data: undefined, isError: true })
    renderWithRouter()

    expect(screen.getByRole('link', { name: 'Instances' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'CLI Console' })).not.toBeInTheDocument()
  })
})
