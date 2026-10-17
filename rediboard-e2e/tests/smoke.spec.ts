import { expect, test } from '@playwright/test'

test('instances page loads and lists the configured Redis instance', async ({ page }) => {
  await page.goto('/')

  await expect(page.getByRole('heading', { name: 'RediBoard' })).toBeVisible()
  await expect(page.getByRole('table')).toBeVisible()
  await expect(page.getByRole('row', { name: /Local Redis/i })).toBeVisible()
})
