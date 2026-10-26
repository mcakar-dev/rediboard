import { describe, expect, it } from 'vitest'
import type { KeySummary } from '@/api/types'
import { buildNamespaceTree, formatBytes, formatTtl } from './namespaceTree'

describe('namespaceTree', () => {
  it('givenEmptyKeysList_whenBuildNamespaceTree_thenReturnsEmptyArray', () => {
    expect(buildNamespaceTree([])).toEqual([])
  })

  it('givenColonDelimitedKeys_whenBuildNamespaceTree_thenGroupsIntoNestedFoldersAndLeaves', () => {
    const keys: KeySummary[] = [
      { key: 'user:101:profile', type: 'hash', ttl: 3600 },
      { key: 'user:101:sessions', type: 'set', ttl: 120 },
      { key: 'healthcheck', type: 'string', ttl: -1 },
    ]

    const tree = buildNamespaceTree(keys)

    expect(tree).toEqual([
      {
        id: 'folder:user',
        label: 'user',
        fullPath: 'user',
        keyCount: 2,
        children: [
          {
            id: 'folder:user:101',
            label: '101',
            fullPath: 'user:101',
            keyCount: 2,
            children: [
              {
                id: 'leaf:user:101:profile',
                label: 'profile',
                fullPath: 'user:101:profile',
                keyCount: 1,
                children: [],
                keyItem: { key: 'user:101:profile', type: 'hash', ttl: 3600 },
              },
              {
                id: 'leaf:user:101:sessions',
                label: 'sessions',
                fullPath: 'user:101:sessions',
                keyCount: 1,
                children: [],
                keyItem: { key: 'user:101:sessions', type: 'set', ttl: 120 },
              },
            ],
          },
        ],
      },
      {
        id: 'leaf:healthcheck',
        label: 'healthcheck',
        fullPath: 'healthcheck',
        keyCount: 1,
        children: [],
        keyItem: { key: 'healthcheck', type: 'string', ttl: -1 },
      },
    ])
  })

  it('givenFolderPrefixCollisionAndDelimiterOnlyKey_whenBuildNamespaceTree_thenPreservesBothNodes', () => {
    const keys: KeySummary[] = [
      { key: 'user:101', type: 'hash', ttl: -1 },
      { key: 'user', type: 'string', ttl: 30 },
      { key: ':::', type: 'string', ttl: -1 },
    ]

    const tree = buildNamespaceTree(keys)

    expect(tree).toHaveLength(3)
    expect(tree[0].id).toBe('folder:user')
    expect(tree[1].id).toBe('leaf:user')
    expect(tree[2].id).toBe('leaf::::')
  })

  it('givenLeafKeyScannedBeforeItsPrefixChildren_whenBuildNamespaceTree_thenKeepsLeafAndFolderAsSiblings', () => {
    const keys: KeySummary[] = [
      { key: 'user', type: 'string', ttl: 30 },
      { key: 'user:101', type: 'hash', ttl: -1 },
    ]

    const tree = buildNamespaceTree(keys)

    expect(tree.map((node) => node.id)).toEqual(['leaf:user', 'folder:user'])
    expect(tree[0].children).toEqual([])
    expect(tree[0].keyItem).toEqual({ key: 'user', type: 'string', ttl: 30 })
    expect(tree[1].keyItem).toBeUndefined()
    expect(tree[1].children).toHaveLength(1)
  })

  it('givenTtlValues_whenFormatTtl_thenReturnsReadableString', () => {
    expect(formatTtl(-1)).toBe('No Limit')
    expect(formatTtl(-2)).toBe('Expired')
    expect(formatTtl(0)).toBe('0s')
    expect(formatTtl(3600)).toBe('3600s')
  })

  it('givenByteCounts_whenFormatBytes_thenReturnsReadableUnitString', () => {
    expect(formatBytes(512)).toBe('512 B')
    expect(formatBytes(2048)).toBe('2.0 KB')
    expect(formatBytes(1_572_864)).toBe('1.50 MB')
  })
})
