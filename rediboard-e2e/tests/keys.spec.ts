import { expect, test } from '@playwright/test'
import { createUniquePrefix, deleteKeys, executeCli, resolveFirstInstance } from './helpers/redisFixture'

const TEST_DB = 1

test.describe('Key Browser and all data type editors', () => {
  let instanceId = ''
  let createdKeys: string[] = []

  test.beforeAll(async ({ request }) => {
    const instance = await resolveFirstInstance(request)
    instanceId = instance.id
  })

  test.beforeEach(() => {
    createdKeys = []
  })

  test.afterEach(async ({ request }) => {
    await deleteKeys(request, instanceId, TEST_DB, createdKeys)
  })

  test('givenStringKey_whenCreatedEditedTtlUpdatedAndDeleted_thenPersistsAcrossOperations', async ({
    page,
  }) => {
    const prefix = createUniquePrefix('str')
    const stringKey = `${prefix}:user:profile`
    createdKeys.push(stringKey)

    await page.goto(`/instances/${encodeURIComponent(instanceId)}/databases/${TEST_DB}/keys`)
    await page.getByLabel('Key pattern filter').fill(`${prefix}:*`)
    await page.getByRole('button', { name: 'Filter' }).click()
    await expect(page.getByText('No keys found matching the current filter.')).toBeVisible()

    await page.getByRole('button', { name: 'New Key' }).click()
    const createDialog = page.getByRole('dialog', { name: 'Create String Key' })
    await createDialog.getByLabel('Key Name').fill(stringKey)
    await createDialog.getByLabel('Value').fill('{"name":"alice"}')
    await createDialog.getByRole('button', { name: 'Create Key' }).click()

    const detailPanel = page.getByRole('complementary', { name: 'Key detail panel' })
    await expect(detailPanel.getByRole('heading', { name: stringKey })).toBeVisible()

    await detailPanel.getByRole('button', { name: 'Format JSON' }).click()
    await expect(detailPanel.getByLabel('String key value editor')).toHaveValue(/{\n\s+"name": "alice"\n}/)

    await detailPanel.getByLabel('String key value editor').fill('{"name":"bob"}')
    await detailPanel.getByRole('button', { name: 'Save Value' }).click()
    await expect(page.getByText(`Updated key "${stringKey}"`)).toBeVisible()

    await detailPanel.getByLabel('TTL (s):').fill('120')
    await detailPanel.getByRole('button', { name: 'Set TTL' }).click()
    await expect(page.getByText(`Updated TTL for "${stringKey}"`)).toBeVisible()
    await expect(detailPanel.getByRole('button', { name: 'Persist (No Limit)' })).toBeVisible()

    await detailPanel.getByRole('button', { name: 'Persist (No Limit)' }).click()
    await expect(page.getByText(`Removed expiration from "${stringKey}"`)).toBeVisible()

    await page.getByRole('button', { name: 'Tree View' }).click()
    const tree = page.getByRole('tree', { name: 'Key namespace tree' })
    await expect(tree.getByRole('button', { name: stringKey })).toBeVisible()
    await page.getByRole('button', { name: 'Flat View' }).click()

    await detailPanel.getByRole('button', { name: 'Delete Key' }).click()
    const deleteDialog = page.getByRole('dialog', { name: 'Delete Key' })
    await deleteDialog.getByRole('button', { name: 'Delete' }).click()
    await expect(page.getByText(`Deleted key "${stringKey}"`)).toBeVisible()
  })

  test('givenCollectionAndStreamKeys_whenEditedInUi_thenReflectsMutations', async ({
    page,
    request,
  }) => {
    const prefix = createUniquePrefix('types')
    const hashKey = `${prefix}:hash`
    const setKey = `${prefix}:set`
    const listKey = `${prefix}:list`
    const zsetKey = `${prefix}:zset`
    const streamKey = `${prefix}:stream`
    const bulkTwoKey = `${prefix}:bulk2`
    createdKeys.push(hashKey, setKey, listKey, zsetKey, streamKey, bulkTwoKey)

    await executeCli(request, instanceId, TEST_DB, `HSET ${hashKey} role viewer`)
    await executeCli(request, instanceId, TEST_DB, `SADD ${setKey} alpha`)
    await executeCli(request, instanceId, TEST_DB, `RPUSH ${listKey} first`)
    await executeCli(request, instanceId, TEST_DB, `ZADD ${zsetKey} 10 player1`)
    await executeCli(request, instanceId, TEST_DB, `XADD ${streamKey} * event init`)
    await executeCli(request, instanceId, TEST_DB, `SET ${bulkTwoKey} temp`)

    await page.goto(`/instances/${encodeURIComponent(instanceId)}/databases/${TEST_DB}/keys`)
    await page.getByLabel('Key pattern filter').fill(`${prefix}:*`)
    await page.getByRole('button', { name: 'Filter' }).click()

    const detailPanel = page.getByRole('complementary', { name: 'Key detail panel' })

    await page.getByRole('button', { name: hashKey }).click()
    await detailPanel.getByLabel('Hash field name').fill('tier')
    await detailPanel.getByLabel('Hash field value').fill('pro')
    await detailPanel.getByRole('button', { name: 'Save Field' }).click()
    await expect(detailPanel.getByRole('cell', { name: 'tier', exact: true })).toBeVisible()
    await detailPanel.getByRole('button', { name: 'Delete field tier' }).click()
    await expect(detailPanel.getByRole('cell', { name: 'tier', exact: true })).toBeHidden()

    await page.getByRole('button', { name: setKey }).click()
    await detailPanel.getByLabel('New set member').fill('beta')
    await detailPanel.getByRole('button', { name: 'Add Member' }).click()
    await expect(detailPanel.getByRole('cell', { name: 'beta', exact: true })).toBeVisible()
    await detailPanel.getByRole('button', { name: 'Remove member beta' }).click()
    await expect(detailPanel.getByRole('cell', { name: 'beta', exact: true })).toBeHidden()

    await page.getByRole('button', { name: listKey }).click()
    await detailPanel.getByLabel('New list element value').fill('second')
    await detailPanel.getByRole('button', { name: 'Push Element' }).click()
    await expect(detailPanel.getByRole('cell', { name: 'second', exact: true })).toBeVisible()

    await page.getByRole('button', { name: zsetKey }).click()
    await detailPanel.getByLabel('Sorted set member', { exact: true }).fill('player2')
    await detailPanel.getByLabel('Sorted set score', { exact: true }).fill('42')
    await detailPanel.getByRole('button', { name: 'Save Member' }).click()
    await expect(detailPanel.getByRole('cell', { name: 'player2', exact: true })).toBeVisible()

    await page.getByRole('button', { name: streamKey }).click()
    await detailPanel.getByLabel('Stream field name', { exact: true }).fill('action')
    await detailPanel.getByLabel('Stream field value', { exact: true }).fill('login')
    await detailPanel.getByRole('button', { name: 'Add Entry' }).click()
    await expect(detailPanel.getByText('"action":"login"')).toBeVisible()

    await detailPanel.getByRole('button', { name: 'Close key detail panel' }).click()

    await page.getByRole('checkbox', { name: `Select key ${hashKey}` }).check()
    await page.getByRole('checkbox', { name: `Select key ${bulkTwoKey}` }).check()
    await page.getByRole('button', { name: 'Delete Selected (2)' }).click()
    await page.getByRole('dialog', { name: 'Delete Selected Keys' }).getByRole('button', { name: 'Delete' }).click()
    await expect(page.getByText('Deleted 2 keys')).toBeVisible()
    await expect(page.getByRole('button', { name: bulkTwoKey })).toBeHidden()
  })
})
