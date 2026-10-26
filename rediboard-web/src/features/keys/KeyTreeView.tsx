import { useMemo, useState } from 'react'
import type { KeySummary } from '@/api/types'
import { type NamespaceNode, buildNamespaceTree, formatTtl } from './namespaceTree'

export interface KeyTreeViewProps {
  keys: KeySummary[]
  onSelectKey?: (item: KeySummary) => void
}

export function KeyTreeView({ keys, onSelectKey }: KeyTreeViewProps) {
  const tree = useMemo(() => buildNamespaceTree(keys), [keys])
  const [collapsedIds, setCollapsedIds] = useState<Set<string>>(() => new Set())

  const toggleNode = (nodeId: string) => {
    setCollapsedIds((previous) => {
      const next = new Set(previous)
      if (next.has(nodeId)) {
        next.delete(nodeId)
      } else {
        next.add(nodeId)
      }
      return next
    })
  }

  return (
    <ul role="tree" aria-label="Key namespace tree" className="divide-y rounded border dark:divide-neutral-800 dark:border-neutral-700">
      {tree.map((node) => (
        <TreeNodeItem
          key={node.id}
          node={node}
          collapsedIds={collapsedIds}
          onToggle={toggleNode}
          onSelectKey={onSelectKey}
        />
      ))}
    </ul>
  )
}

interface TreeNodeItemProps {
  node: NamespaceNode
  collapsedIds: Set<string>
  onToggle: (nodeId: string) => void
  onSelectKey?: (item: KeySummary) => void
}

function TreeNodeItem({ node, collapsedIds, onToggle, onSelectKey }: TreeNodeItemProps) {
  if (node.children.length === 0 && node.keyItem) {
    const leafItem = node.keyItem
    return (
      <li role="treeitem" aria-selected={false} className="flex items-center justify-between px-3 py-2 text-xs">
        <button
          type="button"
          onClick={() => onSelectKey?.(leafItem)}
          className="text-left font-mono text-neutral-900 hover:underline dark:text-neutral-100"
        >
          {leafItem.key}
        </button>
        <div className="flex items-center gap-3">
          <span className="rounded bg-neutral-100 px-2 py-0.5 font-medium uppercase text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
            {leafItem.type}
          </span>
          <span className="text-neutral-500 dark:text-neutral-400">{formatTtl(leafItem.ttl)}</span>
        </div>
      </li>
    )
  }

  const isExpanded = !collapsedIds.has(node.id)

  return (
    <li role="treeitem" aria-expanded={isExpanded} aria-selected={false} className="text-xs">
      <button
        type="button"
        onClick={() => onToggle(node.id)}
        aria-expanded={isExpanded}
        className="flex w-full items-center justify-between px-3 py-2 text-left font-medium hover:bg-neutral-50 dark:hover:bg-neutral-800/60"
      >
        <span className="flex items-center gap-1.5 font-mono">
          <span aria-hidden="true">{isExpanded ? '▾' : '▸'}</span>
          <span>{node.label}</span>
        </span>
        <span className="rounded-full bg-neutral-200 px-2 py-0.5 text-neutral-700 dark:bg-neutral-700 dark:text-neutral-200">
          {`${node.keyCount} keys`}
        </span>
      </button>
      {isExpanded && (
        <ul role="group" className="border-t pl-4 dark:border-neutral-800">
          {node.children.map((child) => (
            <TreeNodeItem
              key={child.id}
              node={child}
              collapsedIds={collapsedIds}
              onToggle={onToggle}
              onSelectKey={onSelectKey}
            />
          ))}
        </ul>
      )}
    </li>
  )
}
