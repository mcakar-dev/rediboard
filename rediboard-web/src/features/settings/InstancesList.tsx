import { DataTable } from '@/components/data-table/DataTable'
import { useInstances } from '@/hooks/useInstances'
import { instanceColumns } from './instanceColumns'

export function InstancesList() {
  const { data, isLoading, isError } = useInstances()

  if (isLoading) {
    return <p>Loading instances…</p>
  }

  if (isError) {
    return <p role="alert">Failed to load instances.</p>
  }

  if (!data || data.length === 0) {
    return <p>No instances configured.</p>
  }

  return <DataTable columns={instanceColumns} data={data} />
}
