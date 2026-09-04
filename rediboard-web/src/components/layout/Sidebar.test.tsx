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

  it('given the sidebar, when rendered, then shows the Instances navigation link', () => {
    renderWithRouter()

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('href', '/instances')
  })

  it('given the sidebar, when rendered, then shows unimplemented sections as disabled placeholders', () => {
    renderWithRouter()

    const placeholder = screen.getByText('Key Browser')
    expect(placeholder).toHaveAttribute('aria-disabled', 'true')
    expect(screen.queryByRole('link', { name: 'Key Browser' })).not.toBeInTheDocument()
  })

  it('given the current route is /instances, when rendered, then marks the Instances link active', () => {
    renderWithRouter('/instances')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveClass('bg-neutral-200')
  })

  it('given the sidebar is closed, when rendered, then translates it off-canvas for mobile', () => {
    renderWithRouter()

    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toHaveClass('-translate-x-full')
  })

  it('given the sidebar is open, when rendered, then translates it into view and shows a backdrop', () => {
    useUiStore.setState({ sidebarOpen: true })

    renderWithRouter()

    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toHaveClass('translate-x-0')
    expect(document.querySelector('[aria-hidden="true"]')).toBeInTheDocument()
  })

  it('given the sidebar is open, when the backdrop is clicked, then closes the sidebar', async () => {
    const user = userEvent.setup()
    useUiStore.setState({ sidebarOpen: true })
    renderWithRouter()

    await user.click(document.querySelector('[aria-hidden="true"]') as HTMLElement)

    expect(useUiStore.getState().sidebarOpen).toBe(false)
  })

  it('given the sidebar is open, when a nav link is clicked, then closes the sidebar', async () => {
    const user = userEvent.setup()
    useUiStore.setState({ sidebarOpen: true })
    renderWithRouter()

    await user.click(screen.getByRole('link', { name: 'Instances' }))

    expect(useUiStore.getState().sidebarOpen).toBe(false)
  })

  it('given the sidebar is closed, when a nav link is clicked, then leaves it closed', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.click(screen.getByRole('link', { name: 'Instances' }))

    expect(useUiStore.getState().sidebarOpen).toBe(false)
  })
})

