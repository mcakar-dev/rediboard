import { expect, test } from '@playwright/test'
import { resolveFirstInstance } from './helpers/redisFixture'

const SPA_DEEP_ROUTES = ['/keys', '/cli', '/dashboard', '/views'] as const

test.describe('Instance management and SPA routing', () => {
  test('givenConfiguredInstance_whenLoadedAndTested_thenShowsConnectedStatusAndLatencyToast', async ({
    page,
    request,
  }) => {
    const primaryInstance = await resolveFirstInstance(request)

    await page.goto('/')

    await expect(page.getByRole('heading', { name: 'RediBoard' })).toBeVisible()
    await expect(page.getByRole('table')).toBeVisible()
    const instanceRow = page.getByRole('row', { name: new RegExp(primaryInstance.name, 'i') })
    await expect(instanceRow).toBeVisible()
    await expect(instanceRow).toContainText('CONNECTED')

    await page.getByRole('button', { name: `Test connection for ${primaryInstance.name}` }).click()
    await expect(page.getByText(/Connected in \d+ms — Redis/i)).toBeVisible()

    const footer = page.locator('footer')
    await expect(footer.getByText(/^v\d+\.\d+\.\d+/)).toBeVisible()
    const githubLink = footer.getByRole('link', { name: 'GitHub' })
    await expect(githubLink).toHaveAttribute('target', '_blank')
    await expect(githubLink).toHaveAttribute('rel', 'noopener noreferrer')
    const issuesLink = footer.getByRole('link', { name: 'Issues' })
    await expect(issuesLink).toHaveAttribute('target', '_blank')
    await expect(issuesLink).toHaveAttribute('rel', 'noopener noreferrer')
  })

  test('givenDatabaseSelected_whenReloaded_thenPersistsDatabaseSelection', async ({ page }) => {
    await page.goto('/')

    const dbSelect = page.getByLabel('Active database')
    await expect(dbSelect).toBeEnabled()
    await dbSelect.selectOption('1')
    await expect(dbSelect).toHaveValue('1')

    await page.reload()
    await expect(page.getByLabel('Active database')).toHaveValue('1')
  })

  test('givenSingleContainerOrigin_whenReloadingSpaDeepRoutes_thenServesSpaWithout404', async ({
    page,
  }) => {
    for (const route of SPA_DEEP_ROUTES) {
      const response = await page.goto(route)
      expect(response?.status()).toBe(200)
      await expect(page.getByRole('heading', { name: 'RediBoard' })).toBeVisible()
    }
  })
})
