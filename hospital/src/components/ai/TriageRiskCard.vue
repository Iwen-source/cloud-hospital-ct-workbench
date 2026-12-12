<template>
  <div :class="['triage-risk-card', riskCardClass]">
    <div class="triage-risk-card__header">
      <span class="triage-risk-card__eyebrow">综合风险</span>
      <strong>{{ displayRiskLabel }}</strong>
    </div>

    <p class="triage-risk-card__reason">{{ displayRiskReason }}</p>

    <dl class="triage-risk-card__details">
      <div>
        <dt>建议就医时效</dt>
        <dd>{{ suggestedVisitTime || fallbackVisitTime }}</dd>
      </div>
      <div>
        <dt>推荐号源等级</dt>
        <dd>{{ registrationLevelLabel }}</dd>
      </div>
      <div>
        <dt>号源建议理由</dt>
        <dd>{{ registrationReason || fallbackRegistrationReason }}</dd>
      </div>
    </dl>

    <div v-if="emergencySuggested || normalizedWarnings.length" class="triage-risk-card__warnings">
      <strong>急诊提示</strong>
      <p v-for="warning in normalizedWarnings" :key="warning">{{ warning }}</p>
      <p v-if="emergencySuggested && !normalizedWarnings.length">当前描述存在急诊危险信号，建议立即前往急诊或拨打急救电话。</p>
    </div>

    <p class="triage-risk-card__disclaimer">
      AI 风险评估仅用于辅助导诊，不构成医学诊断。若症状突然加重或出现胸痛、呼吸困难、意识障碍、肢体无力、大量出血等情况，请立即前往急诊。
    </p>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  riskLevel?: 'HIGH' | 'MEDIUM' | 'LOW' | ''
  riskLabel?: string
  riskReason?: string
  urgencyLevel?: 'EMERGENCY' | 'URGENT' | 'SOON' | 'ROUTINE' | ''
  suggestedVisitTime?: string
  recommendedRegistrationLevel?: 'EMERGENCY' | 'SPECIALIST' | 'ASSOCIATE_SPECIALIST' | 'GENERAL' | ''
  registrationReason?: string
  emergencySuggested?: boolean
  emergencyWarnings?: string[]
}>()

const riskCardClass = computed(() => {
  switch (props.riskLevel) {
    case 'HIGH':
      return 'risk-card high-risk'
    case 'MEDIUM':
      return 'risk-card medium-risk'
    case 'LOW':
      return 'risk-card low-risk'
    default:
      return 'risk-card unknown-risk'
  }
})

const displayRiskLabel = computed(() => {
  if (props.riskLabel) return props.riskLabel
  if (props.riskLevel === 'HIGH') return '高风险'
  if (props.riskLevel === 'MEDIUM') return '中风险'
  if (props.riskLevel === 'LOW') return '低风险'
  return '暂无法评估'
})

const displayRiskReason = computed(() =>
  props.riskReason || '信息不足，暂无法完成风险评估，请继续补充症状。'
)

const fallbackVisitTime = computed(() => {
  if (props.emergencySuggested || props.urgencyLevel === 'EMERGENCY') return '建议立即前往急诊或拨打急救电话'
  if (props.riskLevel === 'HIGH') return '建议尽快就医'
  if (props.riskLevel === 'MEDIUM') return '建议 1 至 3 天内预约就诊'
  if (props.riskLevel === 'LOW') return '可常规预约门诊，症状加重需重新评估'
  return '请继续补充症状后再评估'
})

const registrationLevelLabel = computed(() => {
  switch (props.recommendedRegistrationLevel) {
    case 'EMERGENCY':
      return '急诊'
    case 'SPECIALIST':
      return '专家号 / 主任医师号'
    case 'ASSOCIATE_SPECIALIST':
      return '副主任医师号 / 专家号'
    case 'GENERAL':
      return '普通号'
    default:
      return props.riskLevel ? '待结合可预约排班确认' : '暂不推荐'
  }
})

const fallbackRegistrationReason = computed(() => {
  if (props.emergencySuggested || props.recommendedRegistrationLevel === 'EMERGENCY') {
    return '存在急诊危险信号，急诊处置优先于普通预约号源。'
  }
  if (props.riskLevel === 'HIGH') return '当前风险较高，建议尽快由高级别号源或相关专科医生评估。'
  if (props.riskLevel === 'MEDIUM') return '当前风险为中风险，优先考虑专家号或副主任医师号，并结合排班和费用选择。'
  if (props.riskLevel === 'LOW') return '当前风险较低，可优先选择价格合适、时间较近且剩余号源充足的普通号。'
  return '信息不足时不建议提前选择号源等级。'
})

const normalizedWarnings = computed(() => props.emergencyWarnings?.filter(Boolean) || [])
</script>

<style scoped>
.triage-risk-card {
  padding: 14px;
  border-radius: 14px;
  color: #0f172a;
  background: linear-gradient(135deg, #ecfeff, #f8fafc);
  border: 1px solid rgba(14, 165, 164, 0.25);
  overflow-wrap: anywhere;
  word-break: break-word;
}

.triage-risk-card.high-risk {
  background: linear-gradient(135deg, #fff1f2 0%, #ffe4e6 100%);
  border-color: #fda4af;
  box-shadow: 0 10px 24px rgba(185, 28, 28, 0.08);
}

.triage-risk-card.medium-risk {
  background: linear-gradient(135deg, #fffbeb 0%, #fef3c7 100%);
  border-color: #facc15;
  box-shadow: 0 10px 24px rgba(180, 83, 9, 0.08);
}

.triage-risk-card.low-risk {
  background: linear-gradient(135deg, #ecfdf5 0%, #dcfce7 100%);
  border-color: #86efac;
  box-shadow: 0 10px 24px rgba(21, 128, 61, 0.08);
}

.triage-risk-card.unknown-risk {
  background: linear-gradient(135deg, #f8fafc, #f1f5f9);
  border-color: #cbd5e1;
}

.triage-risk-card__eyebrow {
  color: #64748b;
  font-size: 12px;
}

.triage-risk-card.high-risk .triage-risk-card__eyebrow {
  color: #991b1b;
}

.triage-risk-card.medium-risk .triage-risk-card__eyebrow {
  color: #92400e;
}

.triage-risk-card.low-risk .triage-risk-card__eyebrow {
  color: #166534;
}

.triage-risk-card__header strong {
  display: block;
  margin: 4px 0 6px;
  font-size: 26px;
  line-height: 1.2;
}

.triage-risk-card.high-risk .triage-risk-card__header strong {
  color: #b91c1c;
}

.triage-risk-card.medium-risk .triage-risk-card__header strong {
  color: #b45309;
}

.triage-risk-card.low-risk .triage-risk-card__header strong {
  color: #15803d;
}

.triage-risk-card__reason,
.triage-risk-card__disclaimer,
.triage-risk-card__warnings p {
  margin: 0;
  line-height: 1.6;
}

.triage-risk-card__details {
  display: grid;
  gap: 9px;
  margin: 12px 0;
}

.triage-risk-card__details div {
  min-width: 0;
}

.triage-risk-card__details dt {
  font-size: 12px;
  color: #64748b;
}

.triage-risk-card__details dd {
  margin: 3px 0 0;
  color: #1f2937;
  line-height: 1.6;
}

.triage-risk-card__warnings {
  display: grid;
  gap: 4px;
  margin: 12px 0;
  color: #991b1b;
}

.triage-risk-card__warnings strong {
  font-size: 13px;
}

.triage-risk-card__disclaimer {
  padding-top: 10px;
  border-top: 1px solid rgba(15, 23, 42, 0.08);
  color: #64748b;
  font-size: 12px;
}
</style>
