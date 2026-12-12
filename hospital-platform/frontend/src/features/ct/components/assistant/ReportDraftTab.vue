<template>
  <div class="assistant-report-tab">
    <div class="record-tab-actions assistant-form-toolbar">
      <el-button size="small" :loading="loading" @click="generateDraft">生成报告草稿</el-button>
      <el-button size="small" @click="insertDiagnosis">引用 AI 诊疗摘要</el-button>
      <el-button size="small">导出报告</el-button>
    </div>

    <el-form label-position="top" class="assistant-record-form structured-editor-form">
      <section class="form-section-card">
        <div class="form-section-title">
          <span></span>
          检查信息
          <small>报告基础</small>
        </div>
        <el-form-item label="检查方式">
          <el-input v-model="report.method" placeholder="CT 平扫 / 待医生确认" />
        </el-form-item>
      </section>

      <section class="form-section-card">
        <div class="form-section-title">
          <span></span>
          影像所见
          <small>结构化描述</small>
        </div>
        <el-form-item label="影像所见">
          <el-input v-model="report.findings" type="textarea" :rows="5" />
        </el-form-item>
      </section>

      <section class="form-section-card">
        <div class="form-section-title">
          <span></span>
          诊断意见
          <small>审核确认</small>
        </div>
        <el-form-item label="影像诊断">
          <el-input v-model="report.impression" type="textarea" :rows="4" />
        </el-form-item>
      </section>

      <section class="form-section-card">
        <div class="form-section-title">
          <span></span>
          建议与备注
          <small>补充信息</small>
        </div>
        <el-form-item label="建议">
          <el-input v-model="report.suggestion" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="报告备注">
          <el-input v-model="report.note" type="textarea" :rows="2" />
        </el-form-item>
      </section>
    </el-form>

    <section class="assistant-card">
      <div class="card-title">报告生成依据</div>
      <p>当前病例：{{ store.selectedCase?.id || '暂无' }}</p>
      <p>预测概率：{{ topProbability }}</p>
      <p>结构化阳性项：{{ positiveLabels }}</p>
    </section>

    <div class="assistant-sticky-actions assistant-bottom-actions">
      <el-alert type="info" :closable="false" title="报告草稿仅供医生审核和修改。" />
      <el-button type="primary" :loading="saving" @click="saveReport">保存报告草稿</el-button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { backend, unwrapResponse } from '../../api/client'
import { useAiAssistantStore } from '../../stores/aiAssistant'
import { useWorkstationStore } from '../../stores/workstation'

const store = useWorkstationStore()
const ai = useAiAssistantStore()
const loading = ref(false)
const saving = ref(false)
const report = reactive({
  method: '头颅 CT 平扫',
  findings: '',
  impression: '',
  suggestion: '',
  note: ''
})

function loadExistingReport() {
  const dbReport = store.currentStudy?.aiReport
  if (!dbReport) return
  report.method = store.currentExamOrder?.itemName || 'CT 检查'
  report.findings = dbReport.findings || ''
  report.impression = dbReport.impression || ''
  report.suggestion = dbReport.maskSummary || ''
  report.note = dbReport.reportUrl || ''
}

const topProbability = computed(() => {
  const entries = Object.entries(store.selectedCase?.probabilities || {}).sort((a, b) => b[1] - a[1])
  return entries.length ? `${entries[0][0]} ${(entries[0][1] * 100).toFixed(1)}%` : '暂无'
})
const positiveLabels = computed(() => {
  const labels = (store.selectedCase?.consensus || []).filter((item) => item.positive || item.positiveVotes > 0).map((item) => item.labelCn)
  return labels.length ? labels.join('，') : '暂无阳性共识'
})

async function generateDraft() {
  loading.value = true
  try {
    const res = await backend.post('/ai/report/draft', {
      caseId: store.selectedCase?.id || '',
      pageContext: store.buildAiPageContext()
    })
    const content = unwrapResponse(res.data)?.content || ''
    report.findings = content
    report.note = 'AI 生成报告草稿，待医生审核。'
  } finally {
    loading.value = false
  }
}

function insertDiagnosis() {
  report.findings = [report.findings, ai.analysis?.summary].filter(Boolean).join('\n')
  report.impression = [report.impression, '请医生结合原始影像审核后确认诊断意见。'].filter(Boolean).join('\n')
}

async function saveReport() {
  if (!store.currentRecord?.recordId) {
    ElMessage.warning('当前为数据集模式，请先打开数据库病历后保存报告')
    return
  }
  saving.value = true
  try {
    const res = await backend.put(`/workbench/records/${store.currentRecord.recordId}/report`, {
      chiefComplaint: store.currentRecord.chiefComplaint || '',
      presentIllness: store.currentRecord.presentIllness || '',
      pastHistory: store.currentRecord.pastHistory || '',
      diagnosis: report.impression,
      aiSuggestion: JSON.stringify({ reportNote: report.note || '' }),
      status: 'DRAFT',
      studyId: store.currentStudy?.studyId,
      examOrderId: store.currentExamOrder?.examOrderId,
      findings: report.findings,
      impression: report.impression,
      maskSummary: report.suggestion,
      reportUrl: report.note
    })
    const context = unwrapResponse(res.data)
    store.currentRecordContext = context
    store.currentRecord = context.record
    store.currentStudy = context.imagingStudies?.[0] || null
    store.currentExamOrder = context.examOrders?.[0] || null
    ElMessage.success('报告草稿已保存')
  } finally {
    saving.value = false
  }
}

watch(() => store.currentStudy?.studyId, loadExistingReport)
onMounted(loadExistingReport)
</script>
