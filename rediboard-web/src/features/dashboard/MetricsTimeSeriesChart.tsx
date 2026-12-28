import { type MouseEvent, useMemo, useState } from 'react'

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
const GRIDLINE_FRACTIONS = [0.25, 0.5, 0.75]

interface ChartCoordinate {
  x: number
  y: number
}

function formatAxisTimestamp(rawTimestamp: string): string {
  const parsed = new Date(rawTimestamp)
  if (Number.isNaN(parsed.getTime())) {
    return rawTimestamp
  }
  return parsed.toISOString().slice(11, 19)
}

function buildSvgGeometry(points: TimeSeriesPoint[]): {
  coordinates: ChartCoordinate[]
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

  return { coordinates, polylinePoints, areaPath, minValue, maxValue, latestValue }
}

export function MetricsTimeSeriesChart({
  title,
  subtitle,
  points,
  strokeClassName,
  fillClassName,
  formatValue,
}: MetricsTimeSeriesChartProps) {
  const [hoveredIndex, setHoveredIndex] = useState<number | null>(null)
  const geometry = useMemo(
    () => (points.length > 0 ? buildSvgGeometry(points) : null),
    [points],
  )

  if (!geometry) {
    return (
      <section
        aria-label={title}
        className="rounded-lg border border-neutral-200 bg-white p-4 shadow-2xs dark:border-neutral-800 dark:bg-neutral-900"
      >
        <div className="mb-3">
          <h3 className="text-sm font-semibold text-neutral-900 dark:text-neutral-100">{title}</h3>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">{subtitle}</p>
        </div>
        <div className="flex h-32 items-center justify-center rounded border border-dashed border-neutral-300 text-xs text-neutral-400 dark:border-neutral-700">
          Waiting for live metrics stream…
        </div>
      </section>
    )
  }

  const activeIndex = hoveredIndex !== null && hoveredIndex < points.length ? hoveredIndex : null
  const activePoint = activeIndex !== null ? points[activeIndex] : null
  const activeCoord = activeIndex !== null ? geometry.coordinates[activeIndex] : null
  const usableHeight = CHART_HEIGHT - PADDING_Y * 2

  const handleMouseMove = (event: MouseEvent<SVGSVGElement>) => {
    const rect = event.currentTarget.getBoundingClientRect()
    if (rect.width <= 0 || points.length === 1) {
      setHoveredIndex(0)
      return
    }
    const relativeX = Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width))
    const nextIndex = Math.round(relativeX * (points.length - 1))
    setHoveredIndex(nextIndex)
  }

  return (
    <section
      aria-label={title}
      className="rounded-lg border border-neutral-200 bg-white p-4 shadow-2xs dark:border-neutral-800 dark:bg-neutral-900"
    >
      <div className="mb-3 flex items-baseline justify-between gap-2">
        <div>
          <h3 className="text-sm font-semibold text-neutral-900 dark:text-neutral-100">{title}</h3>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">{subtitle}</p>
        </div>
        <div className="text-right">
          <span className="font-mono text-base font-semibold text-neutral-900 dark:text-neutral-100">
            {formatValue(activePoint ? activePoint.value : geometry.latestValue)}
          </span>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">
            {activePoint
              ? `@ ${formatAxisTimestamp(activePoint.timestamp)}`
              : `Min ${formatValue(geometry.minValue)} · Max ${formatValue(geometry.maxValue)}`}
          </p>
        </div>
      </div>
      <svg
        role="img"
        aria-label={`${title} time series chart`}
        viewBox={`0 0 ${CHART_WIDTH} ${CHART_HEIGHT}`}
        onMouseMove={handleMouseMove}
        onMouseLeave={() => setHoveredIndex(null)}
        className="h-32 w-full overflow-visible"
      >
        {GRIDLINE_FRACTIONS.map((fraction) => {
          const y = PADDING_Y + usableHeight * fraction
          return (
            <line
              key={fraction}
              x1={PADDING_X}
              x2={CHART_WIDTH - PADDING_X}
              y1={y}
              y2={y}
              strokeDasharray="3 3"
              className="stroke-neutral-200 dark:stroke-neutral-800"
            />
          )
        })}
        <path d={geometry.areaPath} className={fillClassName} />
        <polyline fill="none" strokeWidth="2" points={geometry.polylinePoints} className={strokeClassName} />
        {activeCoord && (
          <>
            <line
              x1={activeCoord.x}
              x2={activeCoord.x}
              y1={PADDING_Y}
              y2={CHART_HEIGHT - PADDING_Y}
              strokeDasharray="2 2"
              className="stroke-neutral-400 dark:stroke-neutral-600"
            />
            <circle cx={activeCoord.x} cy={activeCoord.y} r="3.5" className="fill-neutral-900 dark:fill-neutral-100" />
          </>
        )}
      </svg>
      <div className="mt-1 flex items-center justify-between font-mono text-[10px] text-neutral-400 dark:text-neutral-500">
        <span>{formatAxisTimestamp(points[0].timestamp)}</span>
        <span>{formatAxisTimestamp(points[points.length - 1].timestamp)}</span>
      </div>
    </section>
  )
}
