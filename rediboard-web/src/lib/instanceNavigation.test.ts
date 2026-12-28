import { describe, expect, it } from 'vitest'
import {
  buildCliPath,
  buildDashboardPath,
  buildKeyBrowserPath,
  isCliView,
  isDashboardView,
  isKeyBrowserView,
  resolveDatabaseSwitchPath,
  resolveInstanceSwitchPath,
} from './instanceNavigation'

describe('instanceNavigation', () => {
  it('givenInstanceIdWithSpecialChars_whenBuildingPaths_thenEncodesInstanceId', () => {
    expect(buildKeyBrowserPath('prod/eu-1', 2)).toBe('/instances/prod%2Feu-1/databases/2/keys')
    expect(buildCliPath('prod/eu-1', 3)).toBe('/instances/prod%2Feu-1/databases/3/cli')
    expect(buildDashboardPath('prod/eu-1')).toBe('/instances/prod%2Feu-1/dashboard')
  })

  it('givenVariousPathnames_whenCheckingViewPredicates_thenMatchesExpectedRoutes', () => {
    expect(isKeyBrowserView('/keys')).toBe(true)
    expect(isKeyBrowserView('/instances/local/databases/0/keys')).toBe(true)
    expect(isKeyBrowserView('/instances')).toBe(false)

    expect(isCliView('/cli')).toBe(true)
    expect(isCliView('/instances/local/databases/1/cli')).toBe(true)
    expect(isCliView('/dashboard')).toBe(false)

    expect(isDashboardView('/dashboard')).toBe(true)
    expect(isDashboardView('/instances/local/dashboard')).toBe(true)
    expect(isDashboardView('/views')).toBe(false)
  })

  it('givenCurrentPath_whenResolvingInstanceSwitchPath_thenReturnsTargetRouteOrNull', () => {
    expect(resolveInstanceSwitchPath('/keys', 'staging', 4)).toBe(
      '/instances/staging/databases/4/keys',
    )
    expect(resolveInstanceSwitchPath('/instances/local/databases/0/cli', 'staging', 2)).toBe(
      '/instances/staging/databases/2/cli',
    )
    expect(resolveInstanceSwitchPath('/instances/local/dashboard', 'staging', 5)).toBe(
      '/instances/staging/dashboard',
    )
    expect(resolveInstanceSwitchPath('/instances', 'staging', 0)).toBeNull()
    expect(resolveInstanceSwitchPath('/views', 'staging', 0)).toBeNull()
  })

  it('givenCurrentPath_whenResolvingDatabaseSwitchPath_thenReturnsTargetRouteOrNull', () => {
    expect(resolveDatabaseSwitchPath('/instances/local/databases/0/keys', 'local', 7)).toBe(
      '/instances/local/databases/7/keys',
    )
    expect(resolveDatabaseSwitchPath('/cli', 'local', 9)).toBe('/instances/local/databases/9/cli')
    expect(resolveDatabaseSwitchPath('/instances/local/dashboard', 'local', 1)).toBeNull()
    expect(resolveDatabaseSwitchPath('/instances', 'local', 1)).toBeNull()
  })
})
