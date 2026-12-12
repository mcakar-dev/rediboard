import { expect, test } from '@playwright/test'
import { resolveFirstInstance } from '../tests/helpers/redisFixture'

test.describe('CLI disabled configuration gating', () => {
  test('givenCliDisabledInServerConfig_whenAccessedAcrossApiAndUi_thenBlocksExecutionAndHidesNavigation', async ({
    page,
    request,
  }) => {
    const configResponse = await request.get('/api/config')
    expect(configResponse.ok()).toBeTruthy()
    const configBody = (await configResponse.json()) as { cliEnabled: boolean; version: string }
    expect(configBody).toMatchObject({ cliEnabled: false, version: expect.any(String) })
    expect(configBody.version.trim().length).toBeGreaterThan(0)

    const primaryInstance = await resolveFirstInstance(request)
    const cliApiResponse = await request.post(
      `/api/instances/${encodeURIComponent(primaryInstance.id)}/databases/0/cli`,
      {
        data: { command: 'PING', acknowledgeWarning: false },
      },
    )
    expect(cliApiResponse.status()).toBe(403)
    const errorBody = (await cliApiResponse.json()) as { error: string }
    expect(errorBody.error).toBe('CLI_DISABLED')

    await page.goto('/')
    await expect(page.getByRole('navigation', { name: 'Main navigation' })).toBeVisible()
    await expect(page.getByRole('link', { name: 'Instances' })).toBeVisible()
    await expect(page.getByRole('link', { name: 'CLI Console' })).toBeHidden()

    await page.keyboard.press('Control+k')
    await expect(page.getByRole('dialog')).toBeVisible()
    await expect(page.getByRole('option', { name: 'Go to CLI Console' })).toBeHidden()
    await page.keyboard.press('Escape')

    await page.goto('/cli')
    await expect(page.getByRole('heading', { name: 'CLI Console Disabled' })).toBeVisible()
    await expect(page.getByLabel('Redis CLI Command Input')).toBeHidden()
    await expect(page.getByRole('link', { name: 'Go to Instances' })).toHaveAttribute('href', '/instances')
  })
})
