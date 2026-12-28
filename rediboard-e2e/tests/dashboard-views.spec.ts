import { expect, test } from '@playwright/test'
import { createUniquePrefix, deleteKeys, executeCli, resolveFirstInstance } from './helpers/redisFixture'

const VIEWS_DB = 1

test.describe('Dashboard, Saved Views, Export, Theme, and Command Palette', () => {
  let instanceId = ''
  let seededKey = ''

  test.beforeAll(async ({ request }) => {
    const instance = await resolveFirstInstance(request)
    instanceId = instance.id
  })

  test.afterEach(async ({ request }) => {
    if (seededKey) {
      await deleteKeys(request, instanceId, VIEWS_DB, [seededKey])
      seededKey = ''
    }
  })

  test('givenLiveDashboard_whenViewed_thenShowsKpisLiveStreamAndCharts', async ({ page }) => {
    await page.goto(`/instances/${encodeURIComponent(instanceId)}/dashboard`)

    await expect(page.getByRole('heading', { name: /Dashboard —/ })).toBeVisible()
    await expect(page.getByText('Used Memory', { exact: true })).toBeVisible()
    await expect(page.getByRole('paragraph').filter({ hasText: 'Total Keys' })).toBeVisible()
    await expect(page.getByText('Connected Clients', { exact: true })).toBeVisible()
    await expect(page.getByText('Ops / sec', { exact: true })).toBeVisible()
    await expect(page.getByText('Live', { exact: true })).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Throughput (Ops/sec)' })).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Memory Usage' })).toBeVisible()
  })

  test('givenSavedView_whenCreatedAppliedExportedAndDeleted_thenCompletesLifecycleAndThemeToggle', async ({
    page,
    request,
  }) => {
    const prefix = createUniquePrefix('view')
    seededKey = `${prefix}:item`
    const viewName = `E2E View ${Date.now()}`

    await executeCli(request, instanceId, VIEWS_DB, `SET ${seededKey} active`)

    await page.goto(`/instances/${encodeURIComponent(instanceId)}/databases/${VIEWS_DB}/keys`)
    await page.getByLabel('Key pattern filter').fill(`${prefix}:*`)
    await page.getByRole('button', { name: 'Filter' }).click()
    await expect(page.getByRole('button', { name: seededKey })).toBeVisible()

    const jsonDownloadPromise = page.waitForEvent('download')
    await page.getByRole('button', { name: 'Export' }).click()
    await page.getByRole('menuitem', { name: 'Export JSON' }).click()
    const jsonDownload = await jsonDownloadPromise
    expect(jsonDownload.suggestedFilename()).toContain('.json')

    await page.getByRole('button', { name: 'Save View' }).click()
    const saveDialog = page.getByRole('dialog', { name: 'Save Filter View' })
    await saveDialog.getByLabel('View Name').fill(viewName)
    await saveDialog.getByRole('button', { name: 'Save View' }).click()
    await expect(page.getByText(`Saved view "${viewName}"`)).toBeVisible()

    await page.goto('/views')
    await page.getByLabel('Search saved views').fill(viewName)
    await expect(page.getByText(viewName)).toBeVisible()

    await page.getByRole('button', { name: 'Grid View' }).click()
    await expect(page.getByRole('heading', { name: viewName })).toBeVisible()

    await page.getByRole('button', { name: `Open view ${viewName}` }).click()
    await expect(page).toHaveURL(/pattern=/)
    await expect(page.getByRole('button', { name: seededKey })).toBeVisible()

    await page.goto('/views')
    await page.getByRole('button', { name: `Delete view ${viewName}` }).click()
    await page.getByRole('dialog', { name: 'Delete Saved View' }).getByRole('button', { name: 'Delete' }).click()
    await expect(page.getByText(`Deleted saved view "${viewName}"`)).toBeVisible()

    await page.keyboard.press('Control+k')
    await page.getByRole('option', { name: 'Toggle dark/light theme' }).click()
    await expect(page.locator('html')).toHaveClass(/dark/)
  })
})
