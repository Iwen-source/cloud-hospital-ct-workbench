<template>
  <div class="ai-section imaging-analysis" v-loading="ai.analyzing">
    <div class="risk-card" :class="riskClass">
      <span>综合风险</span>
      <strong>{{ riskLabel }}</strong>
      <p>{{ analysis?.summary || '请选择病例后刷新 AI 分析。' }}</p>
    </div>

    <div class="analysis-grid">
      <div class="ai-info-card">
        <strong>分析方式</strong>
        <p>{{ analysisModeText }}</p>
      </div>
      <div class="ai-info-card">
        <strong>已分析影像</strong>
        <p>{{ analyzedImagesText }}</p>
      </div>
      <div class="ai-info-card">
        <strong>图像质量</strong>
        <p>{{ imageQualityText }}</p>
      </div>
      <div class="ai-info-card">
        <strong>概率最高异常项</strong>
        <p>{{ topProbability }}</p>
      </div>
      <div class="ai-info-card">
        <strong>结构化阳性项</strong>
        <p>{{ positiveLabels }}</p>
      </div>
      <div class="ai-info-card">
        <strong>当前处理结果</strong>
        <p>{{ currentProcessingText }}</p>
      </div>
    </div>

    <div class="diagnosis-quick-actions">
      <el-button v-for="item in quickActions" :key="item.label" size="small" @click="ask(item.prompt)">
        {{ item.label }}
      </el-button>
    </div>

    <div class="finding-list">
      <div v-for="item in analysis?.findings || []" :key="item.name" class="finding-item">
        <strong>{{ item.name }}</strong>
        <span>{{ item.basis }}</span>
        <em>可信度：{{ item.confidence }}</em>
      </div>
      <div v-if="!(analysis?.findings || []).length && analysis?.riskReason" class="finding-item muted">
        <strong>判断依据</strong>
        <span>{{ analysis.riskReason }}</span>
      </div>
      <div v-else-if="!(analysis?.findings || []).length" class="finding-item muted">
        <strong>暂无主要发现</strong>
        <span>{{ noFindingText }}</span>
      </div>
    </div>

    <div class="suggestion-box">
      <strong>复核建议</strong>
      <p v-for="item in analysis?.suggestions || defaultSuggestions" :key="item">{{ item }}</p>
    </div>
    <div v-if="analysis?.keyEvidence?.length" class="suggestion-box">
      <strong>判断依据</strong>
      <p v-for="item in analysis.keyEvidence" :key="item">{{ item }}</p>
    </div>
    <div v-if="analysis?.limitations?.length" class="suggestion-box">
      <strong>分析局限</strong>
      <p v-for="item in analysis.limitations" :key="item">{{ item }}</p>
    </div>
    <el-alert type="info" show-icon :closable="false" :title="analysis?.disclaimer || disclaimer" />
  </div>
</template>

<script setup>
import { computed, onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useAiAssistantStore } from '../stores/aiAssistant'
import { useWorkstationStore } from '../stores/workstation'
import { getRiskClass, getRiskLabel } from '../modules/ai/riskLevel'

const store = useWorkstationStore()
const ai = useAiAssistantStore()
const disclaimer = 'AI 分析仅供医生参考，不能作为最终诊断依据。'
const defaultSuggestions = ['建议结合原始轴位图像复核。', '必要时结合临床症状、既往影像和随访检查。']
const quickActions = [
  { label: '解释判断依据', prompt: '请解释当前判断依据，区分预测概率、结构化标注和处理结果。' },
  { label: '给出复核建议', prompt: '请给出建议重点复核的异常项和平面。' },
  { label: '总结风险', prompt: '请总结当前病例风险级别和不确定性。' },
  { label: '关注高概率项', prompt: '请列出当前预测概率最高的异常项并说明是否需要复核。' }
]

const analysis = computed(() => ai.analysis)
const riskLabel = computed(() => getRiskLabel(analysis.value?.riskLevel))
const riskClass = computed(() => getRiskClass(analysis.value?.riskLevel))
const analysisModeText = computed(() => {
  const mode = analysis.value?.analysisMode
  if (mode === 'VISION') return '视觉分析'
  if (mode === 'HYBRID') return '视觉 + 结构化'
  if (mode === 'STRUCTURED') return '结构化分析'
  if (mode === 'REPORT') return '报告分析'
  if (mode === 'UNSUPPORTED') return '当前模型不支持视觉'
  if (mode === 'ERROR') return '视觉分析失败'
  if (mode === 'STRUCTURED_FALLBACK') return '尚未执行视觉分析'
  return '尚未分析影像'
})
const analyzedImagesText = computed(() => {
  const images = analysis.value?.imagesAnalyzed || []
  if (!images.length) return '暂无'
  return images.map((item) => `${planeLabel(item.view || item.plane)} ${item.sliceIndex ?? ''}${item.overlay ? ' 分割叠加' : ''}`.trim()).join('，')
})
const imageQualityText = computed(() => {
  const value = analysis.value?.imageQuality
  if (value === 'GOOD') return '良好'
  if (value === 'POOR') return '较差'
  if (value === 'LIMITED') return '有限'
  return '未评估'
})
const topProbability = computed(() => {
  const entries = Object.entries(store.selectedCase?.probabilities || {}).sort((a, b) => b[1] - a[1])
  if (!entries.length) return '暂无预测概率'
  return `${entries[0][0]} ${(entries[0][1] * 100).toFixed(1)}%`
})
const positiveLabels = computed(() => {
  const labels = (store.selectedCase?.consensus || [])
    .filter((item) => item.positive || item.positiveVotes > 0)
    .map((item) => `${item.labelCn} ${item.positiveVotes}/${item.totalVotes}`)
  return labels.length ? labels.join('，') : '暂无阳性共识'
})
const currentProcessingText = computed(() => {
  const mode = analysis.value?.analysisMode
  if (mode === 'VISION') return '视觉分析完成'
  if (mode === 'HYBRID') return '视觉与结构化联合分析完成'
  if (mode === 'STRUCTURED') return '结构化分析完成'
  if (mode === 'REPORT') return '已读取CT报告/草稿'
  if (mode === 'UNSUPPORTED') return '模型不支持图像分析'
  if (mode === 'ERROR') return '分析失败'
  if (mode === 'STRUCTURED_FALLBACK') return '当前未执行视觉分析'
  return store.statusText || '等待分析'
})
const noFindingText = computed(() => {
  const mode = analysis.value?.analysisMode
  if (mode === 'UNSUPPORTED') return '当前模型不支持CT图像分析，请切换支持视觉输入的模型。'
  if (mode === 'ERROR') return 'AI分析失败，未将失败结果判定为低风险。'
  if (mode === 'STRUCTURED_FALLBACK') return '当前未执行视觉分析，且缺少结构化阳性证据，需人工复核。'
  return '当前结构化数据未提示明确阳性共识，仍需医生结合原始影像复核。'
})

function planeLabel(value) {
  const plane = String(value || '').toUpperCase()
  if (plane === 'AXIAL') return 'Axial'
  if (plane === 'CORONAL') return 'Coronal'
  if (plane === 'SAGITTAL') return 'Sagittal'
  if (plane === 'VOLUME_3D') return '3D'
  return plane || '影像'
}

async function refresh() {
  try {
    const pageContext = store.buildAiPageContext()
    const visionImages = await store.buildCtVisionImages()
    await ai.analyzeCase(pageContext, visionImages)
  } catch {
    ElMessage.warning(ai.error || 'AI 分析服务暂不可用')
  }
}

async function ask(prompt) {
  store.assistantPanelTab = 'chat'
  await ai.sendMessage(store.buildAiPageContext(), prompt)
}

watch(() => store.selectedCase?.id, () => {
  if (store.selectedCase?.id) refresh()
})

onMounted(() => {
  if (store.selectedCase?.id && !ai.analysis) refresh()
})
</script>
