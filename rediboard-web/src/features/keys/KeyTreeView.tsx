import { type RefObject, useMemo } from 'react'
import { ChevronDown, ChevronRight, Folder } from 'lucide-react'
import type { KeySummary } from '@/api/types'
import { RedisTypeBadge } from '@/components/common/RedisTypeBadge'
import { useExpandableSet } from '@/hooks/useExpandableSet'
import { useVirtualWindow } from '@/hooks/useVirtualWindow'
import { formatTtl } from '@/lib/formatters'
import { type NamespaceNode, buildNamespaceTree } from './namespaceTree'

export const TREE_VIRTUALIZATION_THRESHOLD = 100
const DEFAULT_TREE_ROW_HEIGHT_PX = 33
const DEFAULT_TREE_OVERSCAN_ROWS = 12
const TREE_INDENT_PX = 16
const BASE_HORIZONTAL_PADDING_PX = 12

export interface KeyTreeViewProps {
  keys: KeySummary[]
  activeKeyName?: string
  scrollContainerRef?: RefObject<HTMLElement | null>
  onSelectKey?: (item: KeySummary) => void
}

interface FlatTreeItem {
  id: string
  node: NamespaceNode
  depth: number
  isExpanded: boolean
}

function flattenVisibleTree(
  nodes: NamespaceNode[],
  isCollapsed: (nodeId: string) => boolean,
  depth = 0,
  target: FlatTreeItem[] = [],
): FlatTreeItem[] {
  for (const node of nodes) {
    const isFolder = !(node.children.length === 0 && node.keyItem)
    const isExpanded = isFolder ? !isCollapsed(node.id) : false
    target.push({ id: node.id, node, depth, isExpanded })
    if (isFolder && isExpanded) {
      flattenVisibleTree(node.children, isCollapsed, depth + 1, target)
    }
  }
  return target
}

export function KeyTreeView({
  keys,
  activeKeyName,
  scrollContainerRef,
  onSelectKey,
}: KeyTreeViewProps) {
  const tree = useMemo(() => buildNamespaceTree(keys), [keys])
  const collapsedIds = useExpandableSet<string>()
  const flatItems = useMemo(
    () => flattenVisibleTree(tree, collapsedIds.has),
    [tree, collapsedIds.has],
  )
  const { isVirtualized, startIndex, endIndex, topSpacerHeight, bottomSpacerHeight } =
    useVirtualWindow({
      itemCount: flatItems.length,
      threshold: TREE_VIRTUALIZATION_THRESHOLD,
      rowHeight: DEFAULT_TREE_ROW_HEIGHT_PX,
      overscan: DEFAULT_TREE_OVERSCAN_ROWS,
      scrollContainerRef,
    })
  const visibleItems = isVirtualized ? flatItems.slice(startIndex, endIndex) : flatItems

  return (
    <ul
      role="tree"
      aria-label="Key namespace tree"
      className="divide-y divide-neutral-200 rounded-md border border-neutral-200 dark:divide-neutral-800 dark:border-neutral-800"
    >
      {topSpacerHeight > 0 && (
        <li
          aria-hidden="true"
          data-testid="tree-top-spacer"
          style={{ height: `${topSpacerHeight}px` }}
        />
      )}
      {visibleItems.map((item) => (
        <FlatTreeRow
          key={item.id}
          item={item}
          activeKeyName={activeKeyName}
          onToggle={collapsedIds.toggle}
          onSelectKey={onSelectKey}
        />
      ))}
      {bottomSpacerHeight > 0 && (
        <li
          aria-hidden="true"
          data-testid="tree-bottom-spacer"
          style={{ height: `${bottomSpacerHeight}px` }}
        />
      )}
    </ul>
  )
}

interface FlatTreeRowProps {
  item: FlatTreeItem
  activeKeyName?: string
  onToggle: (nodeId: string) => void
  onSelectKey?: (item: KeySummary) => void
}

function FlatTreeRow({ item, activeKeyName, onToggle, onSelectKey }: FlatTreeRowProps) {
  const { node, depth, isExpanded } = item
  const folderPaddingLeft = depth > 0 ? `${depth * TREE_INDENT_PX}px` : undefined
  const leafPaddingLeft =
    depth > 0 ? `${BASE_HORIZONTAL_PADDING_PX + depth * TREE_INDENT_PX}px` : undefined

  if (node.children.length === 0 && node.keyItem) {
    const leafItem = node.keyItem
    const isSelected = leafItem.key === activeKeyName
    return (
      <li
        role="treeitem"
        aria-level={depth + 1}
        aria-selected={isSelected}
        style={leafPaddingLeft ? { paddingLeft: leafPaddingLeft } : undefined}
        className={`flex items-center justify-between px-3 py-2 text-xs transition-colors ${
          isSelected
            ? 'bg-red-50/70 dark:bg-red-950/35'
            : 'hover:bg-neutral-50 dark:hover:bg-neutral-800/50'
        }`}
      >
        <button
          type="button"
          onClick={() => onSelectKey?.(leafItem)}
          className="text-left font-mono text-neutral-900 hover:text-red-600 hover:underline dark:text-neutral-100 dark:hover:text-red-400"
        >
          {leafItem.key}
        </button>
        <div className="flex items-center gap-3">
          <RedisTypeBadge type={leafItem.type} />
          <span className="font-mono text-neutral-500 dark:text-neutral-400">
            {formatTtl(leafItem.ttl)}
          </span>
        </div>
      </li>
    )
  }

  return (
    <li
      role="treeitem"
      aria-level={depth + 1}
      aria-expanded={isExpanded}
      aria-selected={false}
      style={folderPaddingLeft ? { paddingLeft: folderPaddingLeft } : undefined}
      className="text-xs font-medium"
    >
      <button
        type="button"
        onClick={() => onToggle(node.id)}
        className="flex w-full items-center justify-between px-3 py-2 text-left hover:bg-neutral-50 dark:hover:bg-neutral-800/60"
      >
        <span className="flex items-center gap-1.5 font-mono">
          {isExpanded ? (
            <ChevronDown aria-hidden="true" className="h-3.5 w-3.5 text-neutral-400" />
          ) : (
            <ChevronRight aria-hidden="true" className="h-3.5 w-3.5 text-neutral-400" />
          )}
          <Folder aria-hidden="true" className="h-3.5 w-3.5 text-amber-500 dark:text-amber-400" />
          <span>{node.label}</span>
        </span>
        <span className="rounded-full bg-neutral-200 px-2 py-0.5 text-[11px] text-neutral-700 dark:bg-neutral-700 dark:text-neutral-200">
          {`${node.keyCount} keys`}
        </span>
      </button>
    </li>
  )
}
