export interface TimeSeriesPoint {
  timestamp: string
  value: number
}

export interface MetricsTimeSeriesChartProps {
  title: string
  subtitle: string
  points: TimeSeriesPoint[]
  strokeClassName: string
  fillClassName: string
  formatValue: (value: number) => string
}

const CHART_WIDTH = 480
const CHART_HEIGHT = 120
const PADDING_X = 8
const PADDING_Y = 12

function buildSvgGeometry(points: TimeSeriesPoint[]): {
  polylinePoints: string
  areaPath: string
  minValue: number
  maxValue: number
  latestValue: number
} {
  const values = points.map((point) => point.value)
  const minValue = Math.min(...values)
  const maxValue = Math.max(...values)
  const latestValue = values[values.length - 1]
  const usableWidth = CHART_WIDTH - PADDING_X * 2
  const usableHeight = CHART_HEIGHT - PADDING_Y * 2
  const valueSpan = maxValue - minValue
  const denominator = points.length > 1 ? points.length - 1 : 1

  const coordinates = points.map((point, index) => {
    const x =
      points.length === 1
        ? CHART_WIDTH / 2
        : PADDING_X + (index / denominator) * usableWidth
    const normalizedY = valueSpan === 0 ? 0.5 : (point.value - minValue) / valueSpan
    const y = PADDING_Y + usableHeight - normalizedY * usableHeight
    return { x: Number(x.toFixed(1)), y: Number(y.toFixed(1)) }
  })

  const polylinePoints = coordinates.map((coord) => `${coord.x},${coord.y}`).join(' ')
  const firstCoord = coordinates[0]
  const lastCoord = coordinates[coordinates.length - 1]
  const baselineY = CHART_HEIGHT - PADDING_Y
  const lineSegments = coordinates.map((coord) => `L ${coord.x} ${coord.y}`).join(' ')
  const areaPath = `M ${firstCoord.x} ${baselineY} ${lineSegments} L ${lastCoord.x} ${baselineY} Z`

  return {
    polylinePoints,
    areaPath,
    minValue,
    maxValue,
    latestValue,
  }
}

export function MetricsTimeSeriesChart({
  title,
  subtitle,
  points,
  strokeClassName,
  fillClassName,
  formatValue,
}: MetricsTimeSeriesChartProps) {
  if (points.length === 0) {
    return (
      <section
        aria-label={title}
        className="rounded-lg border bg-white p-4 shadow-xs dark:border-neutral-700 dark:bg-neutral-900"
      >
        <div className="mb-3 flex items-baseline justify-between">
          <div>
            <h3 className="text-sm font-semibold text-neutral-900 dark:text-neutral-100">{title}</h3>
            <p className="text-xs text-neutral-500 dark:text-neutral-400">{subtitle}</p>
          </div>
        </div>
        <div className="flex h-32 items-center justify-center rounded border border-dashed text-xs text-neutral-400 dark:border-neutral-700">
          Waiting for live metrics stream…
        </div>
      </section>
    )
  }

  const { polylinePoints, areaPath, minValue, maxValue, latestValue } = buildSvgGeometry(points)

  return (
    <section
      aria-label={title}
      className="rounded-lg border bg-white p-4 shadow-xs dark:border-neutral-700 dark:bg-neutral-900"
    >
      <div className="mb-3 flex items-baseline justify-between gap-2">
        <div>
          <h3 className="text-sm font-semibold text-neutral-900 dark:text-neutral-100">{title}</h3>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">{subtitle}</p>
        </div>
        <div className="text-right">
          <span className=" font-mono text-base font-semibold text-neutral-900 dark:text-neutral-100">
            {formatValue(latestValue)}
          </span>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">
            Min {formatValue(minValue)} · Max {formatValue(maxValue)}
          </p>
        </div>
      </div>
      <svg
        role="img"
        aria-label={`${title} time series chart`}
        viewBox={`0 0 ${CHART_WIDTH} ${CHART_HEIGHT}`}
        className="h-32 w-full overflow-visible"
      >
        <path d={areaPath} className={fillClassName} />
        <polyline
          fill="none"
          strokeWidth="2"
          points={polylinePoints}
          className={strokeClassName}
        />
      </svg>
    </section>
  )
}
