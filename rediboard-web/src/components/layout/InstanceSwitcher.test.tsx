import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { InstanceSwitcher } from './InstanceSwitcher'

const INSTANCES: InstanceSummary[] = [
  {
    id: 'local-redis',
    name: 'Local Redis',
    host: 'localhost',
    port: 6379,
    status: 'CONNECTED',
    mode: 'STANDALONE',
    readOnly: false,
  },
  {
    id: 'prod-ro',
    name: 'Prod Replica',
    host: 'replica.prod.internal',
    port: 6380,
    status: 'ERROR',
    mode: 'SENTINEL',
    readOnly: true,
  },
]

function LocationDisplay() {
  const location = useLocation()
  return <div data-testid="current-location">{location.pathname}</div>
}

function renderSwitcher(instances: InstanceSummary[] = INSTANCES, initialPath = '/instances') {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <InstanceSwitcher instances={instances} />
      <LocationDisplay />
    </MemoryRouter>,
  )
}

describe('InstanceSwitcher', () => {
  beforeEach(() => {
    localStorage.clear()
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 2 })
    useUiStore.setState({ toasts: [] })
  })

  it('givenNoInstances_whenRendered_thenDisablesTriggerWithPlaceholderText', () => {
    renderSwitcher([])

    const trigger = screen.getByRole('button', { name: 'Active instance' })
    expect(trigger).toBeDisabled()
    expect(trigger).toHaveTextContent('No instances')
  })

  it('givenActiveReadOnlyInstance_whenRendered_thenShowsRoBadgeAndEndpoint', () => {
    useInstanceStore.setState({ activeInstanceId: 'prod-ro', activeDatabase: 0 })
    renderSwitcher()

    const trigger = screen.getByRole('button', { name: 'Active instance' })
    expect(trigger).toHaveTextContent('Prod Replica')
    expect(trigger).toHaveTextContent('replica.prod.internal:6380')
    expect(trigger).toHaveTextContent('RO')
  })

  it('givenOpenPopover_whenSearchingInstances_thenFiltersListAndShowsEmptyMessage', async () => {
    const user = userEvent.setup()
    renderSwitcher()

    await user.click(screen.getByRole('button', { name: 'Active instance' }))
    const searchInput = screen.getByLabelText('Search instances')
    await user.type(searchInput, 'replica')

    expect(screen.getByRole('option', { name: /Prod Replica/i })).toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /Local Redis/i })).not.toBeInTheDocument()

    await user.clear(searchInput)
    await user.type(searchInput, 'does-not-exist')
    expect(screen.getByText('No matching instances')).toBeInTheDocument()

    await user.keyboard('{Escape}')
    expect(screen.queryByLabelText('Search instances')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Active instance' }))
    expect(screen.getByLabelText('Search instances')).toHaveValue('')
  })

  it('givenInstancesRoute_whenInstanceSelected_thenUpdatesStoreAndShowsToast', async () => {
    const user = userEvent.setup()
    renderSwitcher(INSTANCES, '/instances')

    await user.click(screen.getByRole('button', { name: 'Active instance' }))
    await user.click(screen.getByRole('button', { name: /Prod Replica/i }))

    expect(useInstanceStore.getState().activeInstanceId).toBe('prod-ro')
    expect(screen.getByTestId('current-location')).toHaveTextContent('/instances')
    expect(useUiStore.getState().toasts[0]?.message).toBe(
      'Switched active instance to Prod Replica',
    )
  })

  it('givenKeyBrowserRoute_whenInstanceSelected_thenNavigatesToNewInstanceKeysRoute', async () => {
    const user = userEvent.setup()
    renderSwitcher(INSTANCES, '/instances/local-redis/databases/2/keys')

    await user.click(screen.getByRole('button', { name: 'Active instance' }))
    await user.click(screen.getByRole('button', { name: /Prod Replica/i }))

    expect(useInstanceStore.getState().activeInstanceId).toBe('prod-ro')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/prod-ro/databases/2/keys',
    )
  })
})
