import { render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { useInstanceStore } from '@/stores/instanceStore'
import { StatusBar } from './StatusBar'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: vi.fn(),
}))

const mockedUseInstances = vi.mocked(useInstances)
const mockedUseSystemConfig = vi.mocked(useSystemConfig)

describe('StatusBar', () => {
  beforeEach(() => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    mockedUseSystemConfig.mockReturnValue({
      data: { cliEnabled: true, version: '0.2.0' },
    } as unknown as ReturnType<typeof useSystemConfig>)
  })

  it('givenInstancesAreLoading_whenRendered_thenShowsLoadingMessageInsteadOfZero', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('Loading instances…')).toBeInTheDocument()
    expect(screen.queryByText('0 instances configured')).not.toBeInTheDocument()
  })

  it('givenInstancesRequestFailed_whenRendered_thenShowsErrorMessageInsteadOfZero', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('Unable to load instance status')).toBeInTheDocument()
    expect(screen.queryByText('0 instances configured')).not.toBeInTheDocument()
  })

  it('givenNoInstancesConfigured_whenRendered_thenShowsZeroInstances', () => {
    mockedUseInstances.mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })

  it('givenUndefinedDataWithoutLoadingOrError_whenRendered_thenFallsBackToZeroInstances', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })

  it('givenSingleActiveInstance_whenRendered_thenShowsSingularCountAndActiveContext', () => {
    useInstanceStore.setState({ activeInstanceId: 'a', activeDatabase: 3 })
    mockedUseInstances.mockReturnValue({
      data: [
        {
          id: 'a',
          name: 'Local Redis',
          host: 'localhost',
          port: 6379,
          status: 'CONNECTED',
          mode: 'STANDALONE',
          readOnly: false,
        } as InstanceSummary,
      ],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('1 instance configured')).toBeInTheDocument()
    expect(screen.getByText('Local Redis')).toBeInTheDocument()
    expect(screen.getByText('(localhost:6379 · DB 3)')).toBeInTheDocument()
  })

  it('givenMultipleInstances_whenRendered_thenUsesPluralForm', () => {
    mockedUseInstances.mockReturnValue({
      data: [{ id: 'a' } as InstanceSummary, { id: 'b' } as InstanceSummary],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('2 instances configured')).toBeInTheDocument()
  })

  it('givenRuntimeVersionConfigured_whenRendered_thenDisplaysVersionAndSafeGithubLinks', () => {
    mockedUseInstances.mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('v0.2.0')).toBeInTheDocument()

    const githubLink = screen.getByRole('link', { name: 'GitHub' })
    expect(githubLink).toHaveAttribute('href', 'https://github.com/mcakar-dev/rediboard')
    expect(githubLink).toHaveAttribute('target', '_blank')
    expect(githubLink).toHaveAttribute('rel', 'noopener noreferrer')

    const issuesLink = screen.getByRole('link', { name: 'Issues' })
    expect(issuesLink).toHaveAttribute('href', 'https://github.com/mcakar-dev/rediboard/issues')
    expect(issuesLink).toHaveAttribute('target', '_blank')
    expect(issuesLink).toHaveAttribute('rel', 'noopener noreferrer')
  })

  it('givenMissingOrBlankVersion_whenRendered_thenOmitsVersionBadgeAndKeepsLinks', () => {
    mockedUseInstances.mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)
    mockedUseSystemConfig.mockReturnValue({
      data: undefined,
    } as unknown as ReturnType<typeof useSystemConfig>)

    const { rerender } = render(<StatusBar />)

    expect(screen.queryByText(/^v/)).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'GitHub' })).toBeInTheDocument()

    mockedUseSystemConfig.mockReturnValue({
      data: { cliEnabled: true, version: '   ' },
    } as unknown as ReturnType<typeof useSystemConfig>)

    rerender(<StatusBar />)

    expect(screen.queryByText(/^v/)).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Issues' })).toBeInTheDocument()

    mockedUseSystemConfig.mockReturnValue({
      data: { cliEnabled: true, version: null as unknown as string },
    } as unknown as ReturnType<typeof useSystemConfig>)

    rerender(<StatusBar />)

    expect(screen.queryByText(/^v/)).not.toBeInTheDocument()
  })
})
