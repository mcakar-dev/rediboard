import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { Sidebar } from './Sidebar'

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
  })

  it('givenSidebar_whenRendered_thenShowsInstancesNavigationLink', () => {
    renderWithRouter()

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('href', '/instances')
  })

  it('givenSidebar_whenRendered_thenShowsUnimplementedSectionsAsDisabledPlaceholders', () => {
    renderWithRouter()

    const placeholder = screen.getByText('Key Browser')
    expect(placeholder).toHaveAttribute('aria-disabled', 'true')
    expect(screen.queryByRole('link', { name: 'Key Browser' })).not.toBeInTheDocument()
  })

  it('givenCurrentRouteIsInstances_whenRendered_thenMarksInstancesLinkActive', () => {
    renderWithRouter('/instances')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveClass('bg-neutral-200')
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

