import { StringEditor } from '@/components/key-editor/StringEditor'
import type { KeySummary, StringKeyDetailResponse } from '@/api/types'
import { getErrorMessage } from '@/lib/errors'
import { HashKeyDetailSection, SetKeyDetailSection } from './CollectionKeyEditors'
import { KeyDetailErrorAlert } from './KeyDetailErrorAlert'
import { ListKeyDetailSection, ZSetKeyDetailSection } from './OrderedKeyEditors'
import { StreamKeyDetailSection } from './StreamKeyEditor'

const SUPPORTED_EDITOR_TYPES = new Set(['string', 'hash', 'set', 'list', 'zset', 'stream'])

export interface KeyTypeEditorSwitchProps {
  instanceId: string
  database: number
  selectedKey: KeySummary
  readOnly: boolean
  stringDetail: StringKeyDetailResponse | undefined
  isStringLoading: boolean
  isStringError: boolean
  stringError: unknown
  isStringSaving: boolean
  onRetryString: () => void
  onSaveString: (newValue: string) => void
  onLoadFullString: () => void
  onDeleted: (deletedKey: string) => void
}

export function KeyTypeEditorSwitch({
  instanceId,
  database,
  selectedKey,
  readOnly,
  stringDetail,
  isStringLoading,
  isStringError,
  stringError,
  isStringSaving,
  onRetryString,
  onSaveString,
  onLoadFullString,
  onDeleted,
}: KeyTypeEditorSwitchProps) {
  const keyType = selectedKey.type
  if (!SUPPORTED_EDITOR_TYPES.has(keyType)) {
    return (
      <p className="text-xs text-neutral-500 dark:text-neutral-400">
        {`Editing '${keyType}' keys is not currently supported.`}
      </p>
    )
  }

  if (keyType === 'string') {
    return (
      <>
        {isStringLoading && <p className="text-xs">Loading key value…</p>}
        {isStringError && (
          <KeyDetailErrorAlert
            message={getErrorMessage(stringError, `Failed to load key "${selectedKey.key}".`)}
            onRetry={onRetryString}
          />
        )}
        {!isStringError && stringDetail && (
          <StringEditor
            key={`editor:${stringDetail.key}`}
            keyName={stringDetail.key}
            value={stringDetail.value}
            valueTruncated={stringDetail.valueTruncated}
            sizeBytes={stringDetail.size}
            memoryUsageBytes={stringDetail.memoryUsageBytes}
            readOnly={readOnly}
            isSaving={isStringSaving}
            onSave={onSaveString}
            onLoadFullValue={onLoadFullString}
          />
        )}
      </>
    )
  }

  if (keyType === 'hash') {
    return (
      <HashKeyDetailSection
        key={`editor:${selectedKey.key}`}
        instanceId={instanceId}
        database={database}
        keyName={selectedKey.key}
        readOnly={readOnly}
        onMissingOrError={onDeleted}
      />
    )
  }

  if (keyType === 'set') {
    return (
      <SetKeyDetailSection
        key={`editor:${selectedKey.key}`}
        instanceId={instanceId}
        database={database}
        keyName={selectedKey.key}
        readOnly={readOnly}
        onMissingOrError={onDeleted}
      />
    )
  }

  if (keyType === 'list') {
    return (
      <ListKeyDetailSection
        key={`editor:${selectedKey.key}`}
        instanceId={instanceId}
        database={database}
        keyName={selectedKey.key}
        readOnly={readOnly}
        onMissingOrError={onDeleted}
      />
    )
  }

  if (keyType === 'zset') {
    return (
      <ZSetKeyDetailSection
        key={`editor:${selectedKey.key}`}
        instanceId={instanceId}
        database={database}
        keyName={selectedKey.key}
        readOnly={readOnly}
        onMissingOrError={onDeleted}
      />
    )
  }

  return (
    <StreamKeyDetailSection
      key={`editor:${selectedKey.key}`}
      instanceId={instanceId}
      database={database}
      keyName={selectedKey.key}
      readOnly={readOnly}
      onMissingOrError={onDeleted}
    />
  )
}
