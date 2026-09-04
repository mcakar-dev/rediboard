import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { StatusBar } from './StatusBar'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

const mockedUseInstances = vi.mocked(useInstances)

describe('StatusBar', () => {
  it('given instances are loading, when rendered, then shows a loading message instead of zero', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('Loading instances…')).toBeInTheDocument()
    expect(screen.queryByText('0 instances configured')).not.toBeInTheDocument()
  })

  it('given the instances request failed, when rendered, then shows an error message instead of zero', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('Unable to load instance status')).toBeInTheDocument()
    expect(screen.queryByText('0 instances configured')).not.toBeInTheDocument()
  })

  it('given no instances are configured, when rendered, then shows zero instances', () => {
    mockedUseInstances.mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })

  it('given data is undefined without loading or error, when rendered, then falls back to zero instances', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })

  it('given exactly one instance, when rendered, then uses the singular form', () => {
    mockedUseInstances.mockReturnValue({
      data: [{ id: 'a' } as InstanceSummary],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('1 instance configured')).toBeInTheDocument()
  })

  it('given multiple instances, when rendered, then uses the plural form', () => {
    mockedUseInstances.mockReturnValue({
      data: [{ id: 'a' } as InstanceSummary, { id: 'b' } as InstanceSummary],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('2 instances configured')).toBeInTheDocument()
  })
})
