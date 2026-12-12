export type RiskLevel = 'HIGH' | 'MEDIUM' | 'LOW' | 'UNDETERMINED' | 'high' | 'medium' | 'low' | ''

export const riskLabelMap: Record<string, string> = {
  HIGH: '高风险',
  MEDIUM: '中风险',
  LOW: '低风险',
  UNDETERMINED: '暂无法评估',
  high: '高风险',
  medium: '中风险',
  low: '低风险'
}

export function normalizeRiskLevel(level?: string | null) {
  const raw = String(level || '').trim()
  if (!raw) return 'UNDETERMINED'
  if (raw.includes('高') || raw.toUpperCase() === 'HIGH') return 'HIGH'
  if (raw.includes('中') || raw.toUpperCase() === 'MEDIUM') return 'MEDIUM'
  if (raw.includes('低') || raw.toUpperCase() === 'LOW') return 'LOW'
  return 'UNDETERMINED'
}

export function getRiskLabel(level?: string | null) {
  const normalized = normalizeRiskLevel(level)
  if (!riskLabelMap[normalized]) {
    console.warn('[ct-risk] unknown risk level', level)
  }
  return riskLabelMap[normalized] || riskLabelMap.UNDETERMINED
}

export function getRiskClass(level?: string | null) {
  const normalized = normalizeRiskLevel(level)
  if (normalized === 'HIGH') return 'high-risk'
  if (normalized === 'MEDIUM') return 'medium-risk'
  if (normalized === 'LOW') return 'low-risk'
  return 'undetermined-risk'
}
