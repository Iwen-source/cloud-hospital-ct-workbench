<template>
  <el-card shadow="hover" class="prescription-ai-panel">
    <template #header>
      <div class="ai-panel-header">
        <div>
          <strong>处方开药 AI</strong>
          <span>智能辅助开药｜处方需医生确认后保存</span>
        </div>
        <el-tag size="small" type="warning" effect="light">需审核</el-tag>
      </div>
    </template>

    <div class="ai-fixed-top">
      <el-alert class="ai-disclaimer" type="warning" title="AI 生成内容仅供医生参考，处方必须经医生审核后生效。" :closable="false" show-icon />

      <div class="ai-toolbar">
        <el-button type="primary" :loading="loading" :disabled="loading" @click="generateFromRecord">
          <el-icon><MagicStick /></el-icon>
          {{ loading ? '正在生成处方' : '根据当前病历生成处方' }}
        </el-button>
        <el-button :loading="loading" :disabled="loading" @click="generateByDiagnosis">根据诊断推荐用药</el-button>
        <el-button :loading="loading" :disabled="loading" @click="checkStock">检查药品库存</el-button>
        <el-button :loading="loading" :disabled="loading" @click="checkRisk">检查过敏与禁忌</el-button>
        <el-button :disabled="loading" @click="clearDraft">清空草稿</el-button>
      </div>
    </div>

    <div class="ai-scroll">
      <div class="record-context">
        <div class="context-title">当前病历上下文</div>
        <div v-if="hasContextRecord" class="context-grid">
          <span>患者姓名</span><p>{{ contextDisplay.patientName }}</p>
          <span>就诊日期</span><p>{{ contextDisplay.visitDate }}</p>
          <span>主诉摘要</span><p>{{ contextDisplay.chiefComplaint }}</p>
          <span>初步诊断</span><p>{{ contextDisplay.diagnosis }}</p>
          <span>病历 ID</span><p>{{ contextDisplay.recordId }}</p>
        </div>
        <p v-else class="context-empty">尚未读取到有效病历，请先进入病历首页完善并保存病历。</p>
      </div>

      <el-alert v-if="result?.summary" class="summary-alert" type="info" :title="result.summary" :closable="false" show-icon />
      <el-alert v-if="errorMessage" class="summary-alert" type="error" :title="errorMessage" :closable="false" show-icon />

      <div v-if="warningItems.length" class="warning-list" aria-label="处方风险提示">
        <div
          v-for="item in warningItems"
          :key="item.id"
          class="warning-item"
          :class="`warning-item--${item.type}`"
        >
          <el-icon><WarningFilled /></el-icon>
          <span>{{ item.message }}</span>
        </div>
      </div>

      <div v-if="draftCards.length" class="draft-list">
        <div v-for="card in draftCards" :key="cardKey(card)" :class="['draft-card', { missing: !card.matched, low: isStockBlocked(card) }]">
          <div class="draft-card-head">
            <div>
              <strong>{{ card.drugName || '未命名药品' }}</strong>
              <div class="tag-row">
                <el-tag size="small" :type="card.matched ? 'success' : 'danger'">{{ card.matchStatus || (card.matched ? '已匹配药品库' : '药库缺失') }}</el-tag>
                <el-tag size="small" :type="stockTagType(card)">{{ card.stockStatus || '库存未知' }}</el-tag>
              </div>
            </div>
            <el-button text type="danger" @click="ignoreCard(card)">忽略</el-button>
          </div>

          <div class="draft-fields">
            <span>规格</span><p>{{ card.specification || '-' }}</p>
            <span>用法用量</span><p>{{ card.usageInstruction || '-' }} {{ card.dosage || '' }}</p>
            <span>频次</span><p>{{ card.frequency || '-' }}</p>
            <span>疗程</span><p>{{ card.daysSupply || 1 }} 天，数量 {{ card.quantity || 1 }}</p>
            <span>注意事项</span><p>{{ card.note || card.stockWarning || '请结合诊断、过敏史和说明书审核。' }}</p>
            <span>推荐理由</span><p>{{ card.recommendReason || card.reason || result?.diagnosisBasis || '-' }}</p>
            <span>风险提示</span><p>{{ card.riskWarning || card.stockWarning || '请医生核对禁忌证、过敏史和并用药。' }}</p>
          </div>

          <div v-if="editingKey === cardKey(card)" class="dose-editor">
            <el-input v-model="editModel.dosage" size="small" placeholder="剂量" />
            <el-select v-model="editModel.frequency" size="small" placeholder="频次">
              <el-option label="每日一次" value="每日一次" />
              <el-option label="每日两次" value="每日两次" />
              <el-option label="每日三次" value="每日三次" />
              <el-option label="需要时" value="需要时" />
            </el-select>
            <el-input-number v-model="editModel.daysSupply" :min="1" size="small" />
            <el-input-number v-model="editModel.quantity" :min="1" size="small" />
            <el-input v-model="editModel.usageInstruction" size="small" placeholder="用法" />
            <div class="edit-actions">
              <el-button size="small" @click="cancelEdit">取消</el-button>
              <el-button type="primary" size="small" @click="saveEdit(card)">保存修改</el-button>
            </div>
          </div>

          <div class="draft-actions">
            <el-button size="small" @click="startEdit(card)">修改剂量</el-button>
            <el-button size="small" @click="showReason(card)">查看理由</el-button>
            <el-button size="small" :disabled="!canAdd(card)" @click="replaceDrug(card)">替换</el-button>
            <el-button type="primary" size="small" :disabled="!canAdd(card)" @click="addToPreselect(card)">加入预选</el-button>
          </div>
        </div>
      </div>

      <el-empty v-else :description="emptyDescription" />

      <div v-if="result?.usageNotes?.length" class="usage-notes">
        <div class="context-title">用药说明</div>
        <p v-for="item in result.usageNotes" :key="item">{{ item }}</p>
      </div>
    </div>

    <div class="ai-chat">
      <el-input v-model="question" type="textarea" :autosize="{ minRows: 2, maxRows: 4 }" resize="none" placeholder="例如：根据当前病历推荐用药，或检查当前处方是否存在禁忌。" @keyup.enter.exact.prevent="askQuestion" />
      <el-button type="primary" :loading="loading" :disabled="loading" @click="askQuestion">发送</el-button>
    </div>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MagicStick, WarningFilled } from '@element-plus/icons-vue'
import { generatePrescriptionAi, checkPrescriptionAiStock, checkPrescriptionAiRisk, getRecordByAppointment } from '../../../api/clinical'
import { useUserStore } from '../../../stores/user'

const props = defineProps<{
  appointmentId?: string
  recordId?: string
  patientInfo?: any
  drugs: any[]
  selectedDrugs: any[]
}>()

const emit = defineEmits<{
  (e: 'add-drug', drug: any): void
  (e: 'replace-drug', drug: any): void
  (e: 'clear-ai-drugs'): void
}>()

const userStore = useUserStore()
const loading = ref(false)
const result = ref<any | null>(null)
const question = ref('')
const ignoredKeys = ref<string[]>([])
const medicalRecord = ref<any | null>(null)
const editingKey = ref('')
const errorMessage = ref('')
const activeRequestId = ref('')
const abortController = ref<AbortController | null>(null)
const editModel = reactive({ dosage: '', frequency: '', daysSupply: 1, quantity: 1, usageInstruction: '' })

const contextIdentity = computed(() => ({
  patientId: stringId(props.patientInfo?.patientId || medicalRecord.value?.patientId),
  appointmentId: stringId(props.appointmentId || medicalRecord.value?.appointmentId),
  recordId: stringId(props.recordId || medicalRecord.value?.recordId),
  visitDate: stringId(medicalRecord.value?.visitDate || props.patientInfo?.workDate || props.patientInfo?.visitDate),
  doctorId: stringId(medicalRecord.value?.doctorId || userStore.userInfo?.userId || userStore.userInfo?.doctorId)
}))

const draftCards = computed(() => {
  const cards = [...(result.value?.matchedDrugs || []), ...(result.value?.missingDrugs || [])]
  return cards.filter((item: any) => !ignoredKeys.value.includes(cardKey(item)))
})

const warningItems = computed(() => {
  const source = [
    ...normalizeWarningSource(result.value?.warnings, 'general'),
    ...normalizeWarningSource(result.value?.stockWarnings, 'stock'),
    ...normalizeWarningSource(result.value?.contraindicationWarnings, 'risk')
  ]
  return deduplicateWarnings(source)
})

const hasContextRecord = computed(() => Boolean(medicalRecord.value?.recordId || medicalRecord.value?.chiefComplaint || medicalRecord.value?.diagnosis))

const contextDisplay = computed(() => {
  const record = medicalRecord.value
  return {
    patientName: record?.patientName || props.patientInfo?.patientName || '-',
    visitDate: record?.visitDate || props.patientInfo?.workDate || props.patientInfo?.visitDate || '-',
    chiefComplaint: compactText(record?.chiefComplaint, '主诉未填写'),
    diagnosis: compactText(record?.diagnosis, '诊断未填写'),
    recordId: stringId(record?.recordId || props.recordId) || '-'
  }
})

const emptyDescription = computed(() => {
  if (errorMessage.value) return ''
  return loading.value ? '正在读取当前病历并生成处方草稿。' : '暂无处方草稿，可根据当前病历生成。'
})

watch(
  () => [
    stringId(props.patientInfo?.patientId),
    stringId(props.appointmentId),
    stringId(props.recordId),
    stringId(props.patientInfo?.workDate || props.patientInfo?.visitDate),
    stringId(userStore.userInfo?.userId || userStore.userInfo?.doctorId)
  ].join(':'),
  () => resetForContextChange(),
  { immediate: true }
)

onBeforeUnmount(() => {
  abortActiveRequest()
})

async function ensureMedicalRecord(config?: any) {
  if (!props.appointmentId) throw new Error('缺少挂号信息，无法读取已保存病历')
  const res = await getRecordByAppointment(props.appointmentId, config)
  const record = res.data || null
  validateLoadedRecord(record)
  medicalRecord.value = record
  if (!medicalRecord.value?.recordId && props.recordId) {
    medicalRecord.value = { ...(medicalRecord.value || {}), recordId: props.recordId }
  }
  return medicalRecord.value
}

function buildCurrentPrescriptionContext(requestId: string, extra: Record<string, any> = {}) {
  const record = medicalRecord.value || {}
  const patient = props.patientInfo || {}
  const patientId = stringId(record.patientId || patient.patientId)
  const appointmentId = stringId(props.appointmentId || record.appointmentId)
  const medicalRecordId = stringId(props.recordId || record.recordId)
  return {
    requestId,
    patientId,
    appointmentId,
    registrationId: appointmentId,
    recordId: medicalRecordId,
    medicalRecordId,
    patientName: record.patientName || patient.patientName || '',
    visitDate: record.visitDate || patient.workDate || patient.visitDate || '',
    doctorId: record.doctorId || userStore.userInfo?.userId || userStore.userInfo?.doctorId || '',
    currentRecord: {
      ...record,
      patientId,
      appointmentId,
      recordId: medicalRecordId,
      medicalRecordId,
      patientName: record.patientName || patient.patientName || '',
      visitDate: record.visitDate || patient.workDate || patient.visitDate || '',
      chiefComplaint: record.chiefComplaint || '',
      presentIllness: record.presentIllness || '',
      pastHistory: record.pastHistory || '',
      allergy: record.allergy || '',
      presentTreat: record.presentTreat || '',
      physique: record.physique || '',
      diagnosis: record.diagnosis || '',
      proposal: record.proposal || '',
      cure: record.cure || '',
      careful: record.careful || '',
      prescriptionText: record.prescriptionText || ''
    },
    medicalRecord: {
      ...record,
      patientId,
      appointmentId,
      recordId: medicalRecordId,
      medicalRecordId
    },
    patient: {
      ...patient,
      patientId,
      patientName: record.patientName || patient.patientName || ''
    },
    drugInventory: props.drugs,
    currentDrugInventory: props.drugs,
    selectedDrugs: props.selectedDrugs,
    currentPatientSelectedDrugs: props.selectedDrugs.filter((drug: any) => sameDrugContext(drug)),
    conversationHistory: [],
    ...extra
  }
}

async function runRequest(action: 'generate' | 'stock' | 'risk', extra: Record<string, any> = {}) {
  abortActiveRequest()
  const requestId = createRequestId()
  abortController.value = new AbortController()
  activeRequestId.value = requestId
  loading.value = true
  errorMessage.value = ''
  result.value = null
  ignoredKeys.value = []
  editingKey.value = ''
  if (action === 'generate') {
    emit('clear-ai-drugs')
  }
  try {
    const config = { timeout: 65000, skipErrorHandler: true, signal: abortController.value.signal } as any
    await ensureMedicalRecord(config)
    assertMedicalRecordUsable(action)
    const context = buildCurrentPrescriptionContext(requestId, extra)
    const requestIdentity = identityFromContext(context)
    const res = action === 'stock'
      ? await checkPrescriptionAiStock({ ...context, items: props.selectedDrugs }, config)
      : action === 'risk'
        ? await checkPrescriptionAiRisk({ ...context, items: props.selectedDrugs.length ? props.selectedDrugs : draftCards.value }, config)
        : await generatePrescriptionAi(context, config)
    if (!isLatestResponse(requestId, requestIdentity, res?.data)) {
      return
    }
    result.value = normalizeAiResult(res.data, requestIdentity)
    if (result.value?.errorMessage) {
      errorMessage.value = result.value.errorMessage
      ElMessage.warning(result.value.errorMessage)
    }
    ignoredKeys.value = []
    if (!draftCards.value.length && action === 'generate') {
      ElMessage.warning('病历信息较少或 AI 未给出可匹配药品，已返回风险提示。')
    }
  } catch (error: any) {
    if (activeRequestId.value !== requestId) return
    if (isAbortError(error)) return
    console.error('处方开药 AI 请求失败:', error)
    errorMessage.value = friendlyAiError(error)
    ElMessage.error(errorMessage.value)
  } finally {
    if (activeRequestId.value === requestId) {
      loading.value = false
      abortController.value = null
    }
  }
}

function friendlyAiError(error: any) {
  const message = String(error?.friendlyMessage || error?.response?.data?.message || error?.message || '')
  if (/timeout|timed out|read timed out|ECONNABORTED/i.test(message)) {
    return 'AI 处方生成超时，请稍后重试或检查 AI 服务状态。'
  }
  if (message.includes('请求超时')) {
    return 'AI 处方生成超时，请稍后重试或检查 AI 服务状态。'
  }
  if (message.includes('病历信息不足') || message.includes('无法准确生成')) {
    return '当前病历信息不足，请先完善病历。'
  }
  if (message.includes('缺少挂号信息') || message.includes('无法读取') || message.includes('暂无有效病历')) {
    return '当前病历信息不足，请先完善病历。'
  }
  return 'AI 处方生成失败，请检查服务配置。'
}

function generateFromRecord() { runRequest('generate') }
function generateByDiagnosis() { runRequest('generate', { question: '请根据当前诊断推荐用药，优先匹配院内药品库。' }) }
function checkStock() { runRequest('stock') }
function checkRisk() { runRequest('risk') }

function askQuestion() {
  const text = question.value.trim()
  if (!text) return
  runRequest('generate', { question: text })
  question.value = ''
}

function clearDraft() {
  result.value = null
  ignoredKeys.value = []
  errorMessage.value = ''
  editingKey.value = ''
  editModel.dosage = ''
  editModel.frequency = ''
  editModel.daysSupply = 1
  editModel.quantity = 1
  editModel.usageInstruction = ''
}

function cardKey(card: any) {
  return [
    contextIdentity.value.patientId,
    contextIdentity.value.appointmentId,
    contextIdentity.value.recordId,
    stringId(card?.drugId || ''),
    stringId(card?.drugName || card?.aiSuggestedDrugName || '')
  ].join(':')
}

function isStockBlocked(card: any) {
  const status = String(card?.stockStatus || '')
  return status.includes('库存不足') || status.includes('缺货') || Number(card?.availableStock ?? card?.drug?.drugStock ?? 0) <= 0
}

function canAdd(card: any) {
  return Boolean(card?.matched && card?.drugId && !isStockBlocked(card))
}

function stockTagType(card: any) {
  const status = String(card?.stockStatus || '')
  if (status.includes('充足')) return 'success'
  if (status.includes('紧缺')) return 'warning'
  return 'danger'
}

function normalizeForPrescription(card: any) {
  const drug = card.drug || {}
  const drugId = String(card.drugId || drug.drugId || '')
  const drugName = card.drugName || drug.drugName || ''
  return {
    ...drug,
    drugId,
    drugName,
    specification: card.specification || drug.specification || '',
    unit: card.unit || drug.unit || '盒',
    drugStock: Number(card.availableStock ?? drug.drugStock ?? 0),
    price: Number(card.price ?? drug.price ?? 0),
    manufacturer: card.manufacturer || drug.manufacturer || '',
    stockStatus: card.stockStatus || '',
    riskWarning: card.riskWarning || '',
    precautions: card.precautions || drug.precautions || '',
    isAntibiotic: card.isAntibiotic ?? drug.isAntibiotic ?? false,
    dosage: card.dosage || '',
    frequency: card.frequency || '',
    daysSupply: Number(card.daysSupply || 1),
    quantity: Number(card.quantity || 1),
    usageInstruction: card.usageInstruction || '',
    source: 'ai',
    sourcePatientId: contextIdentity.value.patientId,
    sourceAppointmentId: contextIdentity.value.appointmentId,
    sourceRecordId: contextIdentity.value.recordId
  }
}

function addToPreselect(card: any) {
  if (!canAdd(card)) {
    ElMessage.warning(card?.stockWarning || '该药品不能加入预选')
    return
  }
  emit('add-drug', normalizeForPrescription(card))
}

function replaceDrug(card: any) {
  if (!canAdd(card)) return
  emit('replace-drug', normalizeForPrescription(card))
}

function ignoreCard(card: any) {
  ignoredKeys.value.push(cardKey(card))
}

function showReason(card: any) {
  const reason = card?.recommendReason || card?.reason || result.value?.diagnosisBasis || '暂无推荐理由。'
  const risk = card?.riskWarning || card?.stockWarning || '请医生核对过敏史、禁忌证和并用药。'
  ElMessageBox.alert(`${reason}\n\n${risk}`, '推荐理由', {
    confirmButtonText: '知道了',
    customClass: 'prescription-ai-reason-dialog'
  })
}

function startEdit(card: any) {
  editingKey.value = cardKey(card)
  editModel.dosage = card.dosage || ''
  editModel.frequency = card.frequency || ''
  editModel.daysSupply = Number(card.daysSupply || 1)
  editModel.quantity = Number(card.quantity || 1)
  editModel.usageInstruction = card.usageInstruction || ''
}

function cancelEdit() {
  editingKey.value = ''
}

function saveEdit(card: any) {
  card.dosage = editModel.dosage
  card.frequency = editModel.frequency
  card.daysSupply = editModel.daysSupply
  card.quantity = editModel.quantity
  card.usageInstruction = editModel.usageInstruction
  editingKey.value = ''
}

function resetForContextChange() {
  abortActiveRequest()
  activeRequestId.value = createRequestId()
  loading.value = false
  medicalRecord.value = null
  question.value = ''
  clearDraft()
  emit('clear-ai-drugs')
}

function abortActiveRequest() {
  if (abortController.value) {
    abortController.value.abort()
    abortController.value = null
  }
}

function isAbortError(error: any) {
  return error?.name === 'AbortError' ||
    error?.name === 'CanceledError' ||
    error?.code === 'ERR_CANCELED' ||
    String(error?.message || '').toLowerCase().includes('canceled')
}

function stringId(value: any) {
  return value === null || value === undefined ? '' : String(value)
}

function createRequestId() {
  return `prescription-ai-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}

function compactText(value: any, fallback: string) {
  const text = String(value || '').replace(/\s+/g, ' ').trim()
  if (!text) return fallback
  return text
}

function sameDrugContext(drug: any) {
  if (!drug?.sourcePatientId && !drug?.sourceAppointmentId && !drug?.sourceRecordId) return true
  return String(drug.sourcePatientId || '') === contextIdentity.value.patientId &&
    String(drug.sourceAppointmentId || '') === contextIdentity.value.appointmentId &&
    String(drug.sourceRecordId || '') === contextIdentity.value.recordId
}

function validateLoadedRecord(record: any) {
  if (!record) throw new Error('当前患者暂无有效病历，请先保存病历后再生成处方。')
  const expectedAppointmentId = stringId(props.appointmentId)
  const expectedRecordId = stringId(props.recordId)
  const expectedPatientId = stringId(props.patientInfo?.patientId)
  if (expectedAppointmentId && stringId(record.appointmentId) && stringId(record.appointmentId) !== expectedAppointmentId) {
    throw new Error('读取到的病历与当前挂号不一致，已停止生成处方。')
  }
  if (expectedRecordId && stringId(record.recordId) && stringId(record.recordId) !== expectedRecordId) {
    throw new Error('读取到的病历与当前病历ID不一致，已停止生成处方。')
  }
  if (expectedPatientId && stringId(record.patientId) && stringId(record.patientId) !== expectedPatientId) {
    throw new Error('读取到的病历与当前患者不一致，已停止生成处方。')
  }
}

function assertMedicalRecordUsable(action: 'generate' | 'stock' | 'risk') {
  if (action !== 'generate') return
  const record = medicalRecord.value || {}
  const fields = [
    record.chiefComplaint,
    record.presentIllness,
    record.diagnosis,
    record.proposal,
    record.cure,
    record.physique
  ].map(value => String(value || '').trim())
  if (!fields.some(text => text.length >= 4)) {
    throw new Error('当前病历信息不足，无法准确生成处方。')
  }
}

function identityFromContext(context: any) {
  return {
    requestId: stringId(context.requestId),
    patientId: stringId(context.patientId),
    appointmentId: stringId(context.appointmentId),
    recordId: stringId(context.medicalRecordId || context.recordId),
    visitDate: stringId(context.visitDate),
    doctorId: stringId(context.doctorId)
  }
}

function identityFromResponse(data: any) {
  const record = data?.context?.record || {}
  return {
    requestId: stringId(data?.requestId),
    patientId: stringId(data?.patientId || record.patientId),
    appointmentId: stringId(data?.appointmentId || record.appointmentId),
    recordId: stringId(data?.medicalRecordId || data?.recordId || record.recordId),
    visitDate: stringId(data?.visitDate || record.visitDate),
    doctorId: stringId(data?.doctorId || record.doctorId)
  }
}

function normalizeAiResult(data: any, requestIdentity: any) {
  const normalized = {
    ...(data || {}),
    requestId: data?.requestId || requestIdentity.requestId,
    patientId: data?.patientId || requestIdentity.patientId,
    appointmentId: data?.appointmentId || requestIdentity.appointmentId,
    recordId: data?.recordId || requestIdentity.recordId,
    medicalRecordId: data?.medicalRecordId || requestIdentity.recordId,
    visitDate: data?.visitDate || requestIdentity.visitDate,
    doctorId: data?.doctorId || requestIdentity.doctorId
  }
  const normalizeCard = (card: any) => {
    const drug = card?.drug || {}
    const matched = Boolean(card?.matched && (card?.drugId || drug.drugId))
    const drugName = matched ? (drug.drugName || card.drugName || '') : (card?.drugName || '')
    return {
      ...(card || {}),
      aiSuggestedDrugName: card?.aiSuggestedDrugName || card?.requestedDrugName || card?.drugName || '',
      drugId: matched ? String(drug.drugId || card.drugId || '') : String(card?.drugId || ''),
      drugName,
      specification: matched ? (drug.specification || card.specification || '') : (card?.specification || ''),
      unit: matched ? (drug.unit || card.unit || '盒') : (card?.unit || '盒'),
      price: matched ? Number(drug.price ?? card.price ?? 0) : Number(card?.price ?? 0),
      manufacturer: matched ? (drug.manufacturer || card.manufacturer || '') : (card?.manufacturer || ''),
      sourcePatientId: requestIdentity.patientId,
      sourceAppointmentId: requestIdentity.appointmentId,
      sourceRecordId: requestIdentity.recordId
    }
  }
  normalized.matchedDrugs = (normalized.matchedDrugs || []).map(normalizeCard)
  normalized.missingDrugs = (normalized.missingDrugs || []).map(normalizeCard)
  normalized.allDrugs = (normalized.allDrugs || []).map(normalizeCard)
  normalized.warnings = deduplicateWarningMessages(normalized.warnings)
  normalized.stockWarnings = deduplicateWarningMessages(normalized.stockWarnings)
  normalized.contraindicationWarnings = deduplicateWarningMessages(normalized.contraindicationWarnings)
  return normalized
}

function isLatestResponse(requestId: string, requestIdentity: any, data: any) {
  if (activeRequestId.value !== requestId) return false
  const latest = contextIdentity.value
  if (latest.patientId && latest.patientId !== requestIdentity.patientId) return false
  if (latest.appointmentId && latest.appointmentId !== requestIdentity.appointmentId) return false
  if (latest.recordId && latest.recordId !== requestIdentity.recordId) return false
  if (latest.visitDate && requestIdentity.visitDate && latest.visitDate !== requestIdentity.visitDate) return false
  if (latest.doctorId && requestIdentity.doctorId && latest.doctorId !== requestIdentity.doctorId) return false
  const responseIdentity = identityFromResponse(data)
  if (responseIdentity.requestId && responseIdentity.requestId !== requestId) return false
  if (responseIdentity.patientId && requestIdentity.patientId && responseIdentity.patientId !== requestIdentity.patientId) return false
  if (responseIdentity.appointmentId && requestIdentity.appointmentId && responseIdentity.appointmentId !== requestIdentity.appointmentId) return false
  if (responseIdentity.recordId && requestIdentity.recordId && responseIdentity.recordId !== requestIdentity.recordId) return false
  if (responseIdentity.visitDate && requestIdentity.visitDate && responseIdentity.visitDate !== requestIdentity.visitDate) return false
  if (responseIdentity.doctorId && requestIdentity.doctorId && responseIdentity.doctorId !== requestIdentity.doctorId) return false
  return true
}

function normalizeWarningSource(value: any, type: 'general' | 'stock' | 'risk') {
  const list = Array.isArray(value) ? value : value ? [value] : []
  return list
    .map((item: any) => {
      const message = String(item?.message || item?.title || item || '').replace(/\s+/g, ' ').trim()
      return message ? { type, message } : null
    })
    .filter(Boolean) as Array<{ type: 'general' | 'stock' | 'risk'; message: string }>
}

function deduplicateWarnings(items: Array<{ type: 'general' | 'stock' | 'risk'; message: string }>) {
  const seen = new Set<string>()
  const result: Array<{ id: string; type: 'general' | 'stock' | 'risk'; message: string }> = []
  for (const item of items) {
    const normalizedMessage = item.message.replace(/\s+/g, ' ').trim()
    const key = `${item.type}:${normalizedMessage}`
    if (!normalizedMessage || seen.has(key)) continue
    seen.add(key)
    result.push({
      id: `${item.type}-${hashText(normalizedMessage)}`,
      type: item.type,
      message: normalizedMessage
    })
  }
  return result
}

function deduplicateWarningMessages(value: any) {
  const seen = new Set<string>()
  return (Array.isArray(value) ? value : value ? [value] : [])
    .map((item: any) => String(item?.message || item?.title || item || '').replace(/\s+/g, ' ').trim())
    .filter((message: string) => {
      if (!message || seen.has(message)) return false
      seen.add(message)
      return true
    })
}

function hashText(value: string) {
  let hash = 0
  for (let index = 0; index < value.length; index += 1) {
    hash = ((hash << 5) - hash + value.charCodeAt(index)) | 0
  }
  return Math.abs(hash).toString(36)
}
</script>

<style scoped>
.prescription-ai-panel {
  position: sticky;
  top: var(--prescription-ai-sticky-top, 16px);
  height: calc(100vh - var(--physician-header-height, 56px) - var(--prescription-ai-sticky-top, 16px) - 24px);
  max-height: calc(100vh - var(--physician-header-height, 56px) - var(--prescription-ai-sticky-top, 16px) - 24px);
  min-height: 0;
  align-self: flex-start;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid #d7e8ef;
  border-radius: 14px;
  background: #ffffff;
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.06);
}
.prescription-ai-panel :deep(.el-card__header) {
  flex-shrink: 0;
  padding: 14px 16px 12px;
  border-bottom: 1px solid #e4eff4;
  background: #f8fcfd;
}
.prescription-ai-panel :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow: hidden;
  padding: 12px;
}
.ai-fixed-top {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
}
.ai-panel-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.ai-panel-header strong {
  display: block;
  color: #0f172a;
  font-size: 17px;
  line-height: 1.25;
}
.ai-panel-header span,
.record-context p,
.usage-notes p {
  color: #64748b;
  font-size: 13px;
  line-height: 1.55;
}
.ai-disclaimer {
  flex-shrink: 0;
  border-radius: 10px;
  padding: 8px 10px;
  --el-alert-padding: 8px 10px;
}
.summary-alert {
  border-radius: 10px;
  align-items: flex-start;
}
.prescription-ai-panel :deep(.el-alert__content) {
  min-width: 0;
}
.prescription-ai-panel :deep(.el-alert__icon) {
  margin-top: 2px;
}
.prescription-ai-panel :deep(.el-alert__title) {
  white-space: normal;
  overflow-wrap: anywhere;
  word-break: break-word;
  line-height: 1.55;
}
.ai-disclaimer :deep(.el-alert__title) {
  line-height: 1.45;
  white-space: normal;
}
.ai-toolbar {
  flex-shrink: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.ai-toolbar .el-button {
  margin-left: 0;
  min-height: 32px;
  height: auto;
  padding: 8px 11px;
  white-space: normal;
  border-radius: 8px;
}
.ai-toolbar .el-button:not(.el-button--primary) {
  color: #0f6f86;
  border-color: #b9dde7;
  background: #f7fcfd;
}
.record-context,
.usage-notes,
.draft-card {
  border: 1px solid #dcebf1;
  border-radius: 12px;
  background: #ffffff;
}
.record-context {
  padding: 10px 12px;
}
.usage-notes {
  padding: 10px 12px;
}
.record-context p,
.usage-notes p {
  margin: 6px 0 0;
}
.context-title {
  color: #16384a;
  font-weight: 700;
  font-size: 14px;
}
.context-grid {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr);
  gap: 5px 10px;
  margin-top: 8px;
  font-size: 13px;
}
.context-grid span {
  color: #78909c;
}
.context-grid p {
  margin: 0;
  color: #526071;
  line-height: 1.6;
  white-space: normal;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.context-empty {
  color: #78909c;
  line-height: 1.55;
  white-space: normal;
  overflow-wrap: anywhere;
}
.ai-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 0 4px 2px 0;
  overscroll-behavior: contain;
}
.warning-list,
.draft-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.warning-list {
  width: 100%;
  min-width: 0;
  position: static;
  overflow: visible;
}
.warning-item {
  position: static;
  display: flex;
  align-items: flex-start;
  gap: 10px;
  width: 100%;
  min-width: 0;
  min-height: 0;
  padding: 11px 13px;
  box-sizing: border-box;
  border: 1px solid #f1d5a6;
  border-radius: 10px;
  color: #7a4c08;
  background: #fff7e8;
  line-height: 1.6;
  white-space: normal;
  overflow: visible;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.warning-item--stock {
  border-color: #edd09a;
  background: #fff8e8;
}
.warning-item--risk {
  border-color: #f0c2a0;
  background: #fff3e8;
}
.warning-item--general {
  border-color: #d7dfea;
  background: #f6f8fb;
  color: #475569;
}
.warning-item .el-icon {
  flex: 0 0 auto;
  margin-top: 3px;
  font-size: 16px;
}
.warning-item span {
  flex: 1 1 auto;
  min-width: 0;
  display: block;
  white-space: normal;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.draft-card {
  flex-shrink: 0;
  padding: 12px;
  background: #f7fcfd;
}
.draft-card.missing {
  border-color: #f1caca;
  background: #fffafa;
}
.draft-card.low {
  border-color: #ecd39b;
  background: #fffaf0;
}
.draft-card-head {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  align-items: flex-start;
}
.draft-card-head strong {
  color: #0f172a;
  font-size: 15px;
}
.tag-row,
.draft-actions,
.edit-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-top: 7px;
}
.draft-fields {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr);
  gap: 6px 10px;
  margin-top: 10px;
  color: #526071;
  font-size: 13px;
}
.draft-fields span {
  color: #78909c;
}
.draft-fields p {
  margin: 0;
  line-height: 1.55;
  white-space: normal;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.dose-editor {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin-top: 10px;
}
.dose-editor .el-input:last-of-type,
.edit-actions {
  grid-column: 1 / -1;
}
.draft-actions {
  justify-content: flex-end;
}
.draft-actions .el-button {
  min-height: 30px;
  border-radius: 7px;
  margin-left: 0;
}
.ai-chat {
  flex-shrink: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 10px;
  align-items: end;
  padding-top: 10px;
  border-top: 1px solid #dcebf1;
  background: #ffffff;
}
.ai-chat :deep(.el-textarea__inner) {
  line-height: 1.55;
}
.ai-chat .el-button {
  height: 40px;
  color: #fff;
  font-weight: 700;
  border-radius: 8px;
}
@media (max-width: 920px) {
  .prescription-ai-panel {
    position: static;
    height: auto;
    max-height: none;
  }
  .ai-chat,
  .dose-editor {
    grid-template-columns: 1fr;
  }
}
</style>
