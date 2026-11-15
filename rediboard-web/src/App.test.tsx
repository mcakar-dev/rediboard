import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import App from './App'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: vi.fn(),
}))

describe('App', () => {
  it('givenAppRenders_whenInstancesAreLoading_thenShowsRediBoardHeading', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as ReturnType<typeof useInstances>)
    vi.mocked(useSystemConfig).mockReturnValue({
      data: { cliEnabled: true },
      isError: false,
    } as unknown as ReturnType<typeof useSystemConfig>)

    render(<App />)

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
  })
})
