import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { Header } from './Header'

describe('Header', () => {
  beforeEach(() => {
    useUiStore.setState({ theme: 'light', sidebarOpen: false })
  })

  it('given the header, when rendered, then shows the app title', () => {
    render(<Header />)

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
  })

  it('given the header, when rendered, then stacks above the mobile Sidebar overlay (z-40) with an opaque background', () => {
    render(<Header />)

    const header = screen.getByRole('heading', { name: 'RediBoard' }).closest('header')
    expect(header).toHaveClass('relative', 'z-50', 'bg-white', 'dark:bg-neutral-900')
  })

  it('given light theme, when rendered, then shows the moon icon to switch to dark', () => {
    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('🌙')
  })

  it('given dark theme, when rendered, then shows the sun icon to switch to light', () => {
    useUiStore.setState({ theme: 'dark' })

    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('☀️')
  })

  it('given the theme toggle button, when clicked, then toggles the store theme', async () => {
    const user = userEvent.setup()
    render(<Header />)

    await user.click(screen.getByRole('button', { name: 'Toggle theme' }))

    expect(useUiStore.getState().theme).toBe('dark')
  })

  it('given the sidebar is closed, when rendered, then the toggle button reflects collapsed state', () => {
    render(<Header />)

    const toggle = screen.getByRole('button', { name: 'Toggle sidebar' })
    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    expect(toggle).toHaveAttribute('aria-controls', 'main-sidebar')
  })

  it('given the sidebar is open, when rendered, then the toggle button reflects expanded state', () => {
    useUiStore.setState({ sidebarOpen: true })

    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle sidebar' })).toHaveAttribute('aria-expanded', 'true')
  })

  it('given the sidebar toggle button, when clicked, then toggles the sidebar state', async () => {
    const user = userEvent.setup()
    render(<Header />)

    await user.click(screen.getByRole('button', { name: 'Toggle sidebar' }))

    expect(useUiStore.getState().sidebarOpen).toBe(true)
  })
})
