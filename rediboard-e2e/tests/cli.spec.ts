import { expect, test } from '@playwright/test'
import { createUniquePrefix, resolveFirstInstance } from './helpers/redisFixture'

const CLI_TEST_DB = 2

async function submitCommand(
  cliInput: ReturnType<import('@playwright/test').Page['getByLabel']>,
  executeButton: ReturnType<import('@playwright/test').Page['getByRole']>,
  command: string,
) {
  await cliInput.fill(command)
  await expect(executeButton).toBeEnabled()
  await cliInput.press('Enter')
}

test.describe('CLI Console safety guard and execution', () => {
  let instanceId = ''

  test.beforeAll(async ({ request }) => {
    const instance = await resolveFirstInstance(request)
    instanceId = instance.id
  })

  test('givenCliConsole_whenExecutingCommandsAndSafetyGates_thenHandlesTranscriptAndConfirmations', async ({
    page,
  }) => {
    const prefix = createUniquePrefix('cli')
    const cliKey = `${prefix}:greeting`

    await page.goto(`/instances/${encodeURIComponent(instanceId)}/databases/${CLI_TEST_DB}/cli`)

    const cliInput = page.getByLabel('Redis CLI Command Input')
    const executeButton = page.getByRole('button', { name: 'Execute' })
    await expect(cliInput).toBeVisible()

    await submitCommand(cliInput, executeButton, 'PING')
    await expect(page.getByTestId('cli-transcript')).toContainText('PONG')

    await submitCommand(cliInput, executeButton, `SET ${cliKey} hello`)
    await expect(page.getByTestId('cli-transcript')).toContainText('OK')

    await submitCommand(cliInput, executeButton, `GET ${cliKey}`)
    await expect(page.getByTestId('cli-transcript')).toContainText('hello')

    await cliInput.press('ArrowUp')
    await expect(cliInput).toHaveValue(`GET ${cliKey}`)

    await submitCommand(cliInput, executeButton, 'FLUSHALL')
    await expect(page.getByTestId('cli-transcript')).toContainText('BLOCKED_COMMAND')

    await submitCommand(cliInput, executeButton, `KEYS ${prefix}:*`)
    const keysWarning = page.getByRole('region', { name: 'KEYS Command Warning' })
    await expect(keysWarning).toBeVisible()
    await keysWarning.getByRole('button', { name: 'Run KEYS Anyway' }).click()
    await expect(page.getByTestId('cli-transcript')).toContainText(cliKey)

    await submitCommand(cliInput, executeButton, 'FLUSHDB')
    const flushDialog = page.getByRole('dialog', { name: 'Confirm FLUSHDB Execution' })
    await expect(flushDialog).toBeVisible()
    await flushDialog.getByRole('button', { name: 'Flush Database' }).click()
    const lastEntry = page.getByTestId('cli-transcript-entry').last()
    await expect(lastEntry).toContainText('FLUSHDB')
    await expect(lastEntry).toContainText('OK')
  })
})
