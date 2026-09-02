import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { useInstances } from '@/hooks/useInstances'
import App from './App'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

describe('App', () => {
  it('given the app renders, when instances are loading, then shows the RediBoard heading', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as ReturnType<typeof useInstances>)

    render(<App />)

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
  })
})
