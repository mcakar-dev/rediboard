import type { KeySummary } from '@/api/types'

export const DEFAULT_NAMESPACE_DELIMITER = ':'

export interface NamespaceNode {
  id: string
  label: string
  fullPath: string
  keyCount: number
  children: NamespaceNode[]
  keyItem?: KeySummary
}

interface MutableNamespaceNode {
  id: string
  label: string
  fullPath: string
  keyCount: number
  childrenMap: Map<string, MutableNamespaceNode>
  keyItem?: KeySummary
}

export function buildNamespaceTree(
  keys: KeySummary[],
  delimiter: string = DEFAULT_NAMESPACE_DELIMITER,
): NamespaceNode[] {
  const rootMap = new Map<string, MutableNamespaceNode>()

  for (const item of keys) {
    const rawSegments = item.key.split(delimiter).filter((segment) => segment.length > 0)
    const segments = rawSegments.length > 0 ? rawSegments : [item.key]

    let currentMap = rootMap
    let currentPath = ''

    segments.forEach((segment, index) => {
      currentPath = currentPath ? `${currentPath}${delimiter}${segment}` : segment
      const isLeaf = index === segments.length - 1
      const nodeId = isLeaf ? `leaf:${item.key}` : `folder:${currentPath}`

      let node = currentMap.get(nodeId)
      if (!node) {
        node = {
          id: nodeId,
          label: segment,
          fullPath: currentPath,
          keyCount: 0,
          childrenMap: new Map(),
        }
        currentMap.set(nodeId, node)
      }

      node.keyCount += 1
      if (isLeaf) {
        node.keyItem = item
      }
      currentMap = node.childrenMap
    })
  }

  return toImmutableNodes(rootMap)
}

function toImmutableNodes(nodesMap: Map<string, MutableNamespaceNode>): NamespaceNode[] {
  return Array.from(nodesMap.values()).map((node) => ({
    id: node.id,
    label: node.label,
    fullPath: node.fullPath,
    keyCount: node.keyCount,
    children: toImmutableNodes(node.childrenMap),
    ...(node.keyItem ? { keyItem: node.keyItem } : {}),
  }))
}

export function formatTtl(ttl: number): string {
  if (ttl === -1) {
    return 'No Limit'
  }
  if (ttl < 0) {
    return 'Expired'
  }
  return `${ttl}s`
}

const BYTES_PER_KB = 1024
const BYTES_PER_MB = 1024 * 1024

export function formatBytes(bytes: number): string {
  if (bytes < BYTES_PER_KB) {
    return `${bytes} B`
  }
  if (bytes < BYTES_PER_MB) {
    return `${(bytes / BYTES_PER_KB).toFixed(1)} KB`
  }
  return `${(bytes / BYTES_PER_MB).toFixed(2)} MB`
}
