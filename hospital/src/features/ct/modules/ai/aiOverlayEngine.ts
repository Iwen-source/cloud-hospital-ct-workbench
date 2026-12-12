import { getRiskLabel, normalizeRiskLevel } from './riskLevel'

export type RiskLevel = 'low' | 'medium' | 'high' | 'LOW' | 'MEDIUM' | 'HIGH' | 'UNDETERMINED'

export interface BoundingBox {
  x: number
  y: number
  w: number
  h: number
  label?: string
  confidence?: number
}

export interface RiskTagPosition {
  x: number
  y: number
}

const riskColors: Record<RiskLevel, string> = {
  low: '#0f9f8f',
  medium: '#b45309',
  high: '#b91c1c',
  LOW: '#0f9f8f',
  MEDIUM: '#b45309',
  HIGH: '#b91c1c',
  UNDETERMINED: '#64748b'
}

export function drawBoundingBox(ctx: CanvasRenderingContext2D, box: BoundingBox) {
  ctx.save()
  ctx.strokeStyle = '#38bdf8'
  ctx.lineWidth = 2
  ctx.setLineDash([6, 4])
  ctx.strokeRect(box.x, box.y, box.w, box.h)

  const label = [box.label, box.confidence !== undefined ? `${Math.round(box.confidence * 100)}%` : '']
    .filter(Boolean)
    .join(' ')
  if (label) {
    ctx.setLineDash([])
    ctx.font = '12px sans-serif'
    const width = ctx.measureText(label).width + 12
    ctx.fillStyle = 'rgba(14, 165, 233, 0.9)'
    ctx.fillRect(box.x, Math.max(0, box.y - 22), width, 20)
    ctx.fillStyle = '#ffffff'
    ctx.fillText(label, box.x + 6, Math.max(14, box.y - 8))
  }
  ctx.restore()
}

export function drawHeatmap(ctx: CanvasRenderingContext2D, image: CanvasImageSource) {
  ctx.save()
  ctx.globalAlpha = 0.32
  ctx.drawImage(image, 0, 0, ctx.canvas.width, ctx.canvas.height)
  ctx.restore()
}

export function drawRiskTag(ctx: CanvasRenderingContext2D, position: RiskTagPosition, level: RiskLevel) {
  const text = getRiskLabel(level)
  const normalized = normalizeRiskLevel(level)
  ctx.save()
  ctx.font = '12px sans-serif'
  const width = ctx.measureText(text).width + 16
  ctx.fillStyle = riskColors[normalized as RiskLevel] || '#64748b'
  ctx.fillRect(position.x, position.y, width, 24)
  ctx.fillStyle = '#ffffff'
  ctx.fillText(text, position.x + 8, position.y + 16)
  ctx.restore()
}
