<template>
  <el-card shadow="hover" :class="['dashboard-card', 'triage-panel', { embedded: props.embedded }]">
    <template #header>
      <div class="panel-header">
        <div class="panel-heading">
          <div class="panel-title">AI 导诊助手</div>
          <div class="panel-subtitle">辅助选择科室，不会自动提交挂号</div>
        </div>
        <el-button size="small" @click="resetConversation">重新开始</el-button>
      </div>
    </template>

    <el-alert
      v-if="!statusLoading && !serviceAvailable"
      type="info"
      :title="statusMessage || 'AI 导诊服务暂未配置，请联系管理员。'"
      :closable="false"
      show-icon
      class="status-alert"
    />

    <div ref="scrollRef" class="conversation-scroll">
      <div class="chat-messages">
        <div v-for="(msg, idx) in messages" :key="`${msg.role}-${idx}`" :class="['message', msg.role]">
          <div class="message-avatar">
            <el-avatar
              :size="34"
              :icon="msg.role === 'assistant' ? MagicStick : UserFilled"
              :style="msg.role === 'assistant' ? { background: '#1296db' } : { background: '#d7e9ff', color: '#4b5563' }"
            />
          </div>
          <div class="message-main">
            <div class="message-bubble">{{ msg.content }}</div>
          </div>
        </div>

        <div v-if="isFollowupTyping || loading" class="message assistant">
          <div class="message-avatar">
            <el-avatar :size="34" :icon="MagicStick" style="background: #1296db" />
          </div>
          <div class="message-main">
            <div class="message-bubble message-bubble--loading">
              <span>{{ isFollowupTyping ? followupTypingText : '正在综合分析您的情况...' }}</span>
              <span class="typing-dots" aria-hidden="true">
                <i></i>
                <i></i>
                <i></i>
              </span>
            </div>
          </div>
        </div>
      </div>

      <div v-if="emergencyWarnings.length" class="result-section">
        <el-alert
          v-for="warning in emergencyWarnings"
          :key="warning"
          type="error"
          :title="warning"
          :closable="false"
          show-icon
          class="warning-item"
        />
      </div>

      <div v-if="riskAssessmentVisible" class="result-section">
        <TriageRiskCard
          :risk-level="recommendation.riskLevel"
          :risk-label="recommendation.riskLabel"
          :risk-reason="recommendation.riskReason"
          :urgency-level="recommendation.urgencyLevel"
          :suggested-visit-time="recommendation.suggestedVisitTime"
          :recommended-registration-level="recommendation.recommendedRegistrationLevel"
          :registration-reason="recommendation.registrationReason"
          :emergency-suggested="recommendation.emergencySuggested"
          :emergency-warnings="emergencyWarnings"
        />
      </div>

      <div v-if="resultCardVisible" class="result-section">
        <div class="recommendation-card">
          <div class="recommendation-label">推荐科室</div>
          <div class="recommendation-title">{{ recommendation.departmentName || '建议咨询人工导诊' }}</div>
          <div class="recommendation-reason">{{ recommendation.reason || '当前信息不足以精准映射系统科室，建议结合人工导诊进一步确认。' }}</div>
          <div class="recommendation-meta">
            <el-tag v-if="recommendation.riskLevel" size="small" :type="riskTagType">{{ recommendation.riskLabel || recommendation.riskLevel }}</el-tag>
            <el-tag size="small" :type="recommendation.preselectable ? 'success' : 'info'">
              {{ recommendation.preselectable ? '可预选' : '需人工确认' }}
            </el-tag>
            <el-tag v-if="recommendation.emergencySuggested" size="small" type="danger">建议急诊</el-tag>
          </div>
          <div class="recommendation-actions">
            <el-button
              type="primary"
              size="small"
              :disabled="!recommendation.preselectable || !recommendation.departmentId"
              @click="preselectDepartment"
            >
              预选该科室
            </el-button>
            <el-button size="small" @click="resetConversation">重新咨询</el-button>
          </div>
        </div>
      </div>

      <div v-if="registrationAdviceVisible" class="result-section">
        <div class="registration-advice-card">
          <div class="section-title">号源等级建议</div>
          <p>{{ registrationAdviceText }}</p>
          <div v-if="recommendedSchedule" class="schedule-recommendation">
            <el-tag size="small" type="success">AI 推荐</el-tag>
            <span>
              {{ recommendedSchedule.workDate }} {{ recommendedSchedule.timeSlotDesc }}，
              {{ recommendedSchedule.deptName }}，{{ recommendedSchedule.doctorName }}，
              {{ recommendedSchedule.doctorTitle || '医师' }}，{{ recommendedSchedule.registName }}，
              剩余 {{ recommendedSchedule.remainQuota }} 号，费用 ¥{{ formatFee(recommendedSchedule.registFee) }}
            </span>
          </div>
        </div>
      </div>

      <div v-if="questionsToAsk.length" class="result-section">
        <div class="section-title">建议继续补充</div>
        <ul class="follow-up-list">
          <li v-for="question in questionsToAsk" :key="question">{{ question }}</li>
        </ul>
      </div>
    </div>

    <div class="chat-input">
      <el-input
        v-model="inputText"
        type="textarea"
        :rows="3"
        resize="none"
        :placeholder="inputPlaceholder"
        :disabled="!serviceAvailable || interactionLocked"
        @keyup.ctrl.enter="submitMessage"
      />
      <div class="chat-input-actions">
        <span class="input-hint">{{ disclaimer }}</span>
        <el-button type="primary" :disabled="!serviceAvailable || interactionLocked || !inputText.trim()" @click="submitMessage">
          发送
        </el-button>
      </div>
    </div>
  </el-card>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, UserFilled } from '@element-plus/icons-vue'
import { getBookingList } from '../../api/appointment'
import { getTriageStatus, sendTriageMessage } from '../../api/clinical'
import TriageRiskCard from '../../components/ai/TriageRiskCard.vue'
import type { Schedule, TriageDepartmentOption, TriageMessage, TriageRecommendation, TriageResponse } from '../../types'

const FIRST_PROMPT = '您好，我是 AI 导诊助手，请描述您的症状。'
const SECOND_PROMPT = '那请问您具体是哪里不舒服呢？'
const THIRD_PROMPT = '这种情况持续多久了？或者是什么时候发生的？'
const DEFAULT_DISCLAIMER = '导诊建议仅供参考，不能替代医生诊断；挂号前请由患者自行确认。'

const props = withDefaults(defineProps<{
  embedded?: boolean
  departments?: TriageDepartmentOption[]
  schedules?: Schedule[]
}>(), {
  embedded: false,
  departments: () => [],
  schedules: () => []
})

const emit = defineEmits<{
  preselectDepartment: [payload: { departmentId: string; departmentName: string }]
  recommendSchedule: [payload: { scheduleId: string; registrationLevel?: string; departmentId?: string; suggestedDate?: string; schedule?: Schedule }]
}>()

const loading = ref(false)
const isFollowupTyping = ref(false)
const statusLoading = ref(false)
const serviceAvailable = ref(false)
const statusMessage = ref('')
const inputText = ref('')
const scrollRef = ref<HTMLElement | null>(null)
const messages = ref<TriageMessage[]>([])
const questionsToAsk = ref<string[]>([])
const emergencyWarnings = ref<string[]>([])
const serverRecommendedSchedule = ref<Schedule | null>(null)
const recommendation = ref<TriageRecommendation>({
  departmentName: '',
  departmentId: '',
  reason: '',
  emergencySuggested: false,
  preselectable: false
})
const disclaimer = ref(DEFAULT_DISCLAIMER)
const step = ref(0)
const followupTypingText = ref('正在输入')
const triageForm = reactive({
  symptomDescription: '',
  discomfortLocation: '',
  durationText: ''
})
let followupTypingTimer: number | null = null
let followupTypingToken = 0

const resultCardVisible = computed(() =>
  Boolean(recommendation.value.departmentName || recommendation.value.reason || emergencyWarnings.value.length)
)

const riskAssessmentVisible = computed(() =>
  Boolean(recommendation.value.riskLevel || recommendation.value.riskReason || recommendation.value.urgencyLevel)
)

const interactionLocked = computed(() => loading.value || isFollowupTyping.value)

const riskTagType = computed(() => {
  if (recommendation.value.riskLevel === 'HIGH') return 'danger'
  if (recommendation.value.riskLevel === 'LOW') return 'success'
  return 'warning'
})

const inputPlaceholder = computed(() => {
  if (step.value === 0) return '例如：身体不舒服，头晕晕的'
  if (step.value === 1) return '例如：额头上方有点晕'
  if (step.value === 2) return '例如：半小时前，刚刚发生'
  return '如需继续补充，请输入更多症状、伴随情况或检查结果'
})

const recommendedSchedule = computed(() => {
  if (serverRecommendedSchedule.value && isScheduleAvailable(serverRecommendedSchedule.value)) {
    return serverRecommendedSchedule.value
  }
  if (!recommendation.value.riskLevel || recommendation.value.emergencySuggested || recommendation.value.recommendedRegistrationLevel === 'EMERGENCY') {
    return null
  }
  return pickRecommendedSchedule(props.schedules)
})

const registrationAdviceVisible = computed(() =>
  Boolean(recommendation.value.riskLevel && (recommendation.value.recommendedRegistrationLevel || recommendation.value.registrationReason))
)

const registrationAdviceText = computed(() => {
  if (recommendation.value.emergencySuggested || recommendation.value.recommendedRegistrationLevel === 'EMERGENCY') {
    return '存在急诊危险信号，建议立即前往急诊或拨打急救电话，不建议等待普通门诊排班。'
  }
  const levelText = registrationLevelText(recommendation.value.recommendedRegistrationLevel)
  const reason = recommendation.value.registrationReason || ''
  if (recommendedSchedule.value) {
    return `推荐号源等级：${levelText}。${reason || '已结合当前可预约排班、剩余号源、费用和就诊日期筛选可选排班。'}`
  }
  return `推荐号源等级：${levelText}。${reason || '当前未找到完全匹配且仍有剩余号源的可预约排班，请结合页面列表手动选择或咨询人工导诊。'}`
})

function resetConversation() {
  step.value = 0
  triageForm.symptomDescription = ''
  triageForm.discomfortLocation = ''
  triageForm.durationText = ''
  inputText.value = ''
  questionsToAsk.value = []
  emergencyWarnings.value = []
  recommendation.value = {
    departmentName: '',
    departmentId: '',
    reason: '',
    emergencySuggested: false,
    preselectable: false
  }
  emit('recommendSchedule', { scheduleId: '' })
  serverRecommendedSchedule.value = null
  disclaimer.value = DEFAULT_DISCLAIMER
  messages.value = [{ role: 'assistant', content: FIRST_PROMPT }]
  clearFollowupTypingTimer()
  isFollowupTyping.value = false
  scrollToBottom()
}

async function loadStatus() {
  statusLoading.value = true
  try {
    const res = await getTriageStatus()
    serviceAvailable.value = Boolean(res.data?.available)
    statusMessage.value = res.data?.message || ''
  } catch (error) {
    console.error(error)
    serviceAvailable.value = false
    statusMessage.value = 'AI 导诊服务暂未配置，请联系管理员。'
  } finally {
    statusLoading.value = false
  }
}

async function submitMessage() {
  const content = inputText.value.trim()
  if (!content || interactionLocked.value || !serviceAvailable.value) {
    return
  }

  messages.value.push({ role: 'user', content })
  inputText.value = ''

  if (step.value === 0) {
    triageForm.symptomDescription = content
    step.value = 1
    await delayedAppendAssistantMessage(SECOND_PROMPT)
    return
  }

  if (step.value === 1) {
    triageForm.discomfortLocation = content
    step.value = 2
    await delayedAppendAssistantMessage(THIRD_PROMPT)
    return
  }

  if (step.value === 2) {
    triageForm.durationText = content
  }

  loading.value = true
  const requestStep = step.value <= 2 ? 3 : 4
  step.value = requestStep

  try {
    clearTriageResult()
    const res = await sendTriageMessage({
      step: requestStep,
      symptomDescription: triageForm.symptomDescription,
      discomfortLocation: triageForm.discomfortLocation,
      durationText: triageForm.durationText,
      additionalDetails: requestStep === 4 ? content : '',
      departments: props.departments,
      messages: messages.value
    })
    await applyTriageResult(res.data)
    step.value = 4
    await scrollToBottom()
  } catch (error: any) {
    clearTriageResult()
    console.error(error)
    ElMessage.error(error?.friendlyMessage || 'AI 导诊暂时不可用，请稍后再试')
  } finally {
    loading.value = false
  }
}

async function applyTriageResult(data: TriageResponse) {
  const rawRiskLevel = data.riskLevel || data.recommendation?.riskLevel
  const riskLevel = normalizeRiskLevel(rawRiskLevel)
  if (rawRiskLevel && !riskLevel) {
    console.warn('Invalid triage riskLevel:', rawRiskLevel)
  }
  recommendation.value = {
    departmentName: data.recommendedDepartmentName || data.recommendation?.departmentName || '',
    departmentId: data.recommendedDepartmentId || data.recommendation?.departmentId || '',
    reason: data.reason || data.recommendation?.reason || '',
    riskLevel,
    riskLabel: data.riskLabel || data.recommendation?.riskLabel || riskLevelToLabel(riskLevel),
    riskReason: data.riskReason || data.recommendation?.riskReason || '',
    urgencyLevel: data.urgencyLevel || data.recommendation?.urgencyLevel || '',
    suggestedVisitTime: data.suggestedVisitTime || data.recommendation?.suggestedVisitTime || '',
    recommendedRegistrationLevel: data.recommendedRegistrationLevel || data.recommendation?.recommendedRegistrationLevel || '',
    registrationReason: data.registrationReason || data.recommendation?.registrationReason || '',
    emergencySuggested: Boolean(data.emergencySuggested ?? data.recommendation?.emergencySuggested),
    emergencyWarnings: data.emergencyWarnings || data.recommendation?.emergencyWarnings || [],
    preselectable: Boolean(data.recommendation?.preselectable ?? data.recommendedDepartmentId ?? data.recommendation?.departmentId)
  }
  questionsToAsk.value = data.questionsToAsk?.length ? data.questionsToAsk : (data.followUpQuestions || [])
  emergencyWarnings.value = data.emergencyWarnings || []
  disclaimer.value = data.disclaimer || DEFAULT_DISCLAIMER
  messages.value.push({
    role: 'assistant',
    content: data.reply || '已结合您的情况生成导诊建议，请结合下方推荐科室卡片确认。'
  })
  await resolveServerRecommendedSchedule()
  await nextTick()
  emit('recommendSchedule', {
    scheduleId: recommendedSchedule.value ? String(recommendedSchedule.value.scheduleId) : '',
    registrationLevel: recommendation.value.recommendedRegistrationLevel,
    departmentId: recommendation.value.departmentId,
    suggestedDate: recommendedSchedule.value?.workDate,
    schedule: recommendedSchedule.value || undefined
  })
}

function clearTriageResult() {
  questionsToAsk.value = []
  emergencyWarnings.value = []
  recommendation.value = {
    departmentName: '',
    departmentId: '',
    reason: '',
    emergencySuggested: false,
    preselectable: false
  }
  disclaimer.value = DEFAULT_DISCLAIMER
  serverRecommendedSchedule.value = null
  emit('recommendSchedule', { scheduleId: '' })
}

async function resolveServerRecommendedSchedule() {
  serverRecommendedSchedule.value = null
  if (!recommendation.value.riskLevel || recommendation.value.emergencySuggested || recommendation.value.recommendedRegistrationLevel === 'EMERGENCY') {
    return
  }
  if (!recommendation.value.departmentId) {
    serverRecommendedSchedule.value = pickRecommendedSchedule(props.schedules)
    return
  }
  try {
    const res = await getBookingList({
      page: 1,
      size: 100,
      departmentId: String(recommendation.value.departmentId),
      sortBy: 'date',
      sortOrder: 'asc'
    })
    const content = res.data?.content || []
    serverRecommendedSchedule.value = pickRecommendedSchedule(content)
  } catch (error) {
    console.error(error)
    serverRecommendedSchedule.value = pickRecommendedSchedule(props.schedules)
  }
}

function pickRecommendedSchedule(schedules: Schedule[]) {
  const departmentId = recommendation.value.departmentId
  const departmentName = normalizeDepartmentName(recommendation.value.departmentName)
  const candidates = schedules
    .filter((item) => isScheduleAvailable(item))
    .filter((item) => {
      if (departmentId && String(item.deptId) === String(departmentId)) return true
      return Boolean(departmentName && normalizeDepartmentName(item.deptName) === departmentName)
    })
    .map((item) => ({ item, score: scoreSchedule(item) }))
    .sort((left, right) => {
      if (right.score !== left.score) return right.score - left.score
      const dateCompare = String(left.item.workDate || '').localeCompare(String(right.item.workDate || ''))
      if (dateCompare !== 0) return dateCompare
      if ((right.item.remainQuota || 0) !== (left.item.remainQuota || 0)) return (right.item.remainQuota || 0) - (left.item.remainQuota || 0)
      return Number(left.item.registFee || 0) - Number(right.item.registFee || 0)
    })
  return candidates[0]?.item || null
}

function preselectDepartment() {
  if (!recommendation.value.departmentId || !recommendation.value.departmentName) {
    ElMessage.warning('当前推荐科室暂未映射到系统科室')
    return
  }
  emit('preselectDepartment', {
    departmentId: recommendation.value.departmentId,
    departmentName: recommendation.value.departmentName
  })
}

function normalizeDepartmentName(value?: string) {
  return String(value || '').trim().replace(/\s+/g, '').toLowerCase()
}

function normalizeRiskLevel(value?: string): 'HIGH' | 'MEDIUM' | 'LOW' | undefined {
  const normalized = String(value || '').trim().toUpperCase()
  if (normalized === 'HIGH' || normalized === 'MEDIUM' || normalized === 'LOW') return normalized
  return undefined
}

function riskLevelToLabel(value?: string) {
  if (value === 'HIGH') return '高风险'
  if (value === 'MEDIUM') return '中风险'
  if (value === 'LOW') return '低风险'
  return ''
}

function registrationLevelText(value?: string) {
  if (value === 'EMERGENCY') return '急诊'
  if (value === 'SPECIALIST') return '专家号 / 主任医师号'
  if (value === 'ASSOCIATE_SPECIALIST') return '副主任医师号 / 专家号'
  if (value === 'GENERAL') return '普通号'
  return '待结合排班确认'
}

function isScheduleAvailable(item: Schedule) {
  if (!item) return false
  if (Number(item.remainQuota || 0) <= 0) return false
  const status = String(item.status || '').toUpperCase()
  if (status && !['ACTIVE', 'AVAILABLE'].includes(status)) return false
  const today = new Date()
  const todayText = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`
  return String(item.workDate || '') >= todayText
}

function scoreSchedule(item: Schedule) {
  const target = recommendation.value.recommendedRegistrationLevel
  const title = String(item.doctorTitle || '')
  const registName = String(item.registName || '')
  let score = 0
  if (target === 'SPECIALIST') {
    if (containsAny(registName, ['专家', '主任']) || containsAny(title, ['主任医师', '教授'])) score += 80
    if (containsAny(title, ['副主任医师'])) score += 55
    if (containsAny(registName, ['普通'])) score -= 30
  } else if (target === 'ASSOCIATE_SPECIALIST') {
    if (containsAny(registName, ['专家']) || containsAny(title, ['副主任医师', '主任医师'])) score += 75
    if (containsAny(registName, ['普通'])) score -= 10
  } else if (target === 'GENERAL') {
    if (containsAny(registName, ['普通']) || containsAny(title, ['医师', '主治'])) score += 70
    if (containsAny(title, ['主任医师']) || containsAny(registName, ['专家'])) score -= 15
  }
  score += Math.min(Number(item.remainQuota || 0), 20)
  score -= Math.min(Number(item.registFee || 0) / 20, 10)
  return score
}

function containsAny(value: string, keywords: string[]) {
  return keywords.some((keyword) => value.includes(keyword))
}

function formatFee(value?: number) {
  return Number(value || 0).toFixed(2)
}

async function scrollToBottom() {
  await nextTick()
  if (scrollRef.value) {
    scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  }
}

function clearFollowupTypingTimer() {
  if (followupTypingTimer !== null) {
    window.clearTimeout(followupTypingTimer)
    followupTypingTimer = null
  }
  followupTypingToken += 1
}

async function delayedAppendAssistantMessage(content: string, delay = 900) {
  clearFollowupTypingTimer()
  isFollowupTyping.value = true
  await scrollToBottom()
  const token = followupTypingToken
  await new Promise<void>((resolve) => {
    followupTypingTimer = window.setTimeout(() => {
      followupTypingTimer = null
      if (token !== followupTypingToken) {
        resolve()
        return
      }
      isFollowupTyping.value = false
      messages.value.push({ role: 'assistant', content })
      resolve()
    }, delay)
  })
  await scrollToBottom()
}

onMounted(async () => {
  resetConversation()
  await loadStatus()
})

onBeforeUnmount(() => {
  clearFollowupTypingTimer()
})
</script>

<style scoped>
.triage-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
  border-radius: 18px;
}

.triage-panel :deep(.el-card__header) {
  padding-bottom: 14px;
}

.triage-panel :deep(.el-card__body) {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  gap: 12px;
  padding-top: 8px;
}

.panel-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.panel-heading {
  min-width: 0;
}

.panel-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.panel-subtitle {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}

.status-alert {
  flex-shrink: 0;
}

.conversation-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.chat-messages {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 6px 2px 2px;
}

.message {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  width: 100%;
}

.message.user {
  flex-direction: row-reverse;
}

.message-main {
  display: flex;
  min-width: 0;
}

.message.assistant .message-main {
  max-width: calc(100% - 44px);
}

.message.user .message-main {
  justify-content: flex-end;
  max-width: calc(100% - 44px);
  margin-left: auto;
}

.message-bubble {
  max-width: 100%;
  padding: 14px 16px;
  border: 1px solid #e6edf5;
  border-radius: 18px;
  background: #f6f8fc;
  color: #334155;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.04);
}

.message.user .message-bubble {
  border-color: transparent;
  background: linear-gradient(135deg, #0ea5e9, #0284c7);
  color: #fff;
}

.message-bubble--loading {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: #475569;
}

.typing-dots {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.typing-dots i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.45;
  animation: typing-bounce 1s infinite ease-in-out;
}

.typing-dots i:nth-child(2) {
  animation-delay: 0.12s;
}

.typing-dots i:nth-child(3) {
  animation-delay: 0.24s;
}

.result-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.recommendation-card {
  padding: 16px;
  border: 1px solid #cfe6f4;
  border-radius: 16px;
  background: linear-gradient(180deg, #f8fcff 0%, #edf7fd 100%);
}

.recommendation-label {
  font-size: 12px;
  color: #64748b;
}

.recommendation-title {
  margin-top: 8px;
  font-size: 18px;
  font-weight: 700;
  color: #0f4c5c;
}

.recommendation-reason {
  margin-top: 10px;
  line-height: 1.7;
  color: #355070;
}

.recommendation-meta {
  margin-top: 12px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.recommendation-actions {
  margin-top: 14px;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.registration-advice-card {
  padding: 14px;
  border: 1px solid #dbeafe;
  border-radius: 14px;
  background: linear-gradient(180deg, #f8fbff 0%, #eff6ff 100%);
  color: #334155;
}

.registration-advice-card p {
  margin: 8px 0 0;
  line-height: 1.7;
  overflow-wrap: anywhere;
}

.schedule-recommendation {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 10px;
  line-height: 1.7;
  color: #1e3a8a;
  overflow-wrap: anywhere;
}

.section-title {
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}

.follow-up-list {
  margin: 0;
  padding-left: 18px;
  color: #475569;
  line-height: 1.8;
}

.chat-input {
  flex-shrink: 0;
  border-top: 1px solid #edf2f7;
  padding-top: 12px;
}

.chat-input-actions {
  margin-top: 8px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.input-hint {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}

@keyframes typing-bounce {
  0%,
  80%,
  100% {
    transform: translateY(0);
    opacity: 0.35;
  }

  40% {
    transform: translateY(-3px);
    opacity: 1;
  }
}

@media (max-width: 768px) {
  .panel-header,
  .chat-input-actions {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
