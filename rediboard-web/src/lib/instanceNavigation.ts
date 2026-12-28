const KEY_BROWSER_ROUTE_PATTERN = /^\/instances\/[^/]+\/databases\/\d+\/keys(\/.*)?$/
const CLI_ROUTE_PATTERN = /^\/instances\/[^/]+\/databases\/\d+\/cli(\/.*)?$/
const DASHBOARD_ROUTE_PATTERN = /^\/instances\/[^/]+\/dashboard(\/.*)?$/

export function buildKeyBrowserPath(instanceId: string, database: number): string {
  return `/instances/${encodeURIComponent(instanceId)}/databases/${database}/keys`
}

export function buildCliPath(instanceId: string, database: number): string {
  return `/instances/${encodeURIComponent(instanceId)}/databases/${database}/cli`
}

export function buildDashboardPath(instanceId: string): string {
  return `/instances/${encodeURIComponent(instanceId)}/dashboard`
}

export function isKeyBrowserView(pathname: string): boolean {
  return pathname === '/keys' || KEY_BROWSER_ROUTE_PATTERN.test(pathname)
}

export function isCliView(pathname: string): boolean {
  return pathname === '/cli' || CLI_ROUTE_PATTERN.test(pathname)
}

export function isDashboardView(pathname: string): boolean {
  return pathname === '/dashboard' || DASHBOARD_ROUTE_PATTERN.test(pathname)
}

export function resolveInstanceSwitchPath(
  pathname: string,
  instanceId: string,
  database: number,
): string | null {
  if (isKeyBrowserView(pathname)) {
    return buildKeyBrowserPath(instanceId, database)
  }
  if (isCliView(pathname)) {
    return buildCliPath(instanceId, database)
  }
  if (isDashboardView(pathname)) {
    return buildDashboardPath(instanceId)
  }
  return null
}

export function resolveDatabaseSwitchPath(
  pathname: string,
  instanceId: string,
  database: number,
): string | null {
  if (isKeyBrowserView(pathname)) {
    return buildKeyBrowserPath(instanceId, database)
  }
  if (isCliView(pathname)) {
    return buildCliPath(instanceId, database)
  }
  return null
}
