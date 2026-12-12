<template>
  <aside class="study-sidebar">
    <section class="patient-card">
      <div class="patient-avatar">
        <el-icon><Monitor /></el-icon>
      </div>
      <div>
        <strong>{{ store.currentRecord ? `MR${store.currentRecord.recordId}` : (store.selectedCase?.id || '未选择病例') }}</strong>
        <span>
          {{ store.currentRecord?.patientName || store.selectedCase?.category || '-' }}
          /
          {{ store.currentExamOrder?.itemName || '头颅 CT' }}
        </span>
        <div class="case-status-row">
          <el-tag v-if="store.currentRecord" size="small" type="warning">{{ store.currentRecord.status }}</el-tag>
          <el-tag size="small" type="success">{{ store.volumeInfo ? '已加载影像' : '等待加载' }}</el-tag>
          <el-tag v-if="store.volumeInfo" size="small" type="info">{{ store.volumeInfo.pixelType }}</el-tag>
        </div>
      </div>
    </section>

    <section class="side-card case-list-card">
      <div class="card-title">病历检索</div>
      <el-segmented v-model="store.workbenchMode" :options="modeOptions" class="workbench-mode" />

      <template v-if="store.workbenchMode === 'database'">
        <div class="record-search-grid">
          <el-input v-model="store.recordSearch.keyword" placeholder="病历号 / 诊断关键词" clearable @keyup.enter="reloadRecords" />
          <el-input v-model="store.recordSearch.patientName" placeholder="患者姓名" clearable @keyup.enter="reloadRecords" />
          <el-input v-model="store.recordSearch.patientId" placeholder="患者ID" clearable @keyup.enter="reloadRecords" />
          <el-input v-model="store.recordSearch.examOrderId" placeholder="检查申请号" clearable @keyup.enter="reloadRecords" />
        </div>
        <div class="search-combo">
          <el-select v-model="store.recordSearch.status" clearable placeholder="状态">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已完成" value="COMPLETED" />
            <el-option label="已提交" value="SUBMITTED" />
            <el-option label="已审核" value="REVIEWED" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="reloadRecords" />
        </div>
        <el-table
          class="case-table"
          :data="store.records"
          height="260"
          size="small"
          highlight-current-row
          @row-click="(row) => openRecord(row.recordId)"
        >
          <el-table-column prop="recordId" label="病历" width="78">
            <template #default="{ row }">MR{{ row.recordId }}</template>
          </el-table-column>
          <el-table-column prop="patientName" label="患者" width="70" />
          <el-table-column label="检查" min-width="116">
            <template #default="{ row }">
              <div class="record-study-cell">
                <span>{{ bodyPartText(row.latestStudy?.bodyPart) || row.examOrders?.[0]?.itemName || '-' }}</span>
                <el-tag v-if="row.latestStudy?.sourceType" size="small" effect="plain">{{ row.latestStudy.sourceType }}</el-tag>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="70">
            <template #default="{ row }">
              <el-tag size="small" effect="light">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!store.records.length && !store.loading" description="暂无病历数据，可切换到示例影像库查看" :image-size="56" />
        <el-pagination
          small
          layout="prev, pager, next"
          :total="store.recordsTotal"
          :page-size="store.recordSize"
          v-model:current-page="store.recordPage"
          @current-change="store.searchRecords"
        />
      </template>

      <template v-else>
        <div class="search-combo">
          <el-input v-model="store.keyword" placeholder="搜索示例病例" clearable @keyup.enter="reloadCases" />
          <el-button type="primary" :icon="Search" @click="reloadCases" />
        </div>
        <el-table
          class="case-table"
          :data="store.cases"
          height="230"
          size="small"
          highlight-current-row
          :row-class-name="caseRowClass"
          @row-click="(row) => selectCase(row.id)"
        >
          <el-table-column prop="id" label="病例" min-width="112" />
          <el-table-column prop="category" label="分级" width="58" />
          <el-table-column label="状态" width="96">
            <template #default="{ row }">
              <el-tag :type="statusType(row)" size="small" effect="light">
                {{ statusText(row) }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination
          small
          layout="prev, pager, next"
          :total="store.total"
          :page-size="store.size"
          v-model:current-page="store.page"
          @current-change="store.loadCases"
        />
      </template>
    </section>

    <section class="side-card sequence-card">
      <div class="card-title">序列</div>
      <button
        v-for="(seq, index) in store.selectedCase?.sequences || []"
        :key="seq"
        class="sequence-item"
        :class="{ selected: seq === store.selectedSequence }"
        type="button"
        @click="store.changeSequence(seq)"
      >
        <span>{{ String(index + 1).padStart(2, '0') }}</span>
        <strong>{{ seq }}</strong>
        <em>{{ store.volumeInfo?.shape?.[0] || '-' }}</em>
      </button>
    </section>

    <section class="side-card image-adjust-card">
      <div class="card-title">图像调节</div>

      <div class="adjust-section">
        <label class="adjust-section-title">窗宽窗位</label>
        <div class="preset-pills">
          <button v-for="item in presets" :key="item.value" :class="{ active: store.windowPreset === item.value }" type="button" @click="store.applyWindowPreset(item.value)">
            {{ item.label }}
          </button>
        </div>
        <div class="lumbar-control-grid">
          <el-button size="small" :type="store.autoWindowEnabled ? 'primary' : 'default'" @click="applyAutoWindow">自动窗宽</el-button>
          <el-button size="small" :type="store.autoCropEnabled ? 'primary' : 'default'" @click="toggleAutoCrop">自动裁剪</el-button>
          <el-button v-if="store.isLumbarStudy" size="small" :type="store.viewerLayoutMode === 'lumbar' ? 'primary' : 'default'" @click="applyLumbarLayout">腰椎布局</el-button>
          <el-button v-if="store.isLumbarStudy" size="small" @click="resetLumbarDisplay">重置腰椎</el-button>
        </div>
        <div class="control-grid">
          <el-input-number v-model="wwModel" :step="10" :disabled="store.windowPreset !== 'custom'" />
          <el-input-number v-model="wlModel" :step="10" :disabled="store.windowPreset !== 'custom'" />
        </div>
        <div class="slider-control">
          <el-slider v-model="wwModel" :min="40" :max="3000" :step="10" :disabled="store.windowPreset !== 'custom'" />
          <el-slider v-model="wlModel" :min="-800" :max="800" :step="10" :disabled="store.windowPreset !== 'custom'" />
        </div>
        <div v-if="store.volumeInfo" class="intensity-debug">
          <span>Range {{ intensityRangeText }}</span>
          <span>{{ store.volumeInfo.isHu ? 'HU' : '非 HU/归一化' }}</span>
          <span>窗源 {{ store.windowSource || store.volumeInfo.windowSource || '-' }}</span>
          <span v-if="store.volumeInfo.rangeKind">类型 {{ store.volumeInfo.rangeKind }}</span>
          <span v-if="store.volumeInfo.labelLike">疑似 mask/label</span>
        </div>
      </div>

      <div class="adjust-section">
        <label class="adjust-section-title">滤波器</label>
        <el-segmented class="adjust-segmented" v-model="store.filterMode" :options="filterOptions" />
      </div>

      <div class="adjust-section">
        <label class="adjust-section-title">滤波参数</label>
        <el-slider v-model="store.variance" :min="0.1" :max="3" :step="0.1" />
      </div>

      <div class="adjust-section">
        <label class="adjust-section-title">结果模式</label>
        <el-segmented class="adjust-segmented" v-model="store.resultMode" :options="resultOptions" />
      </div>

      <div class="adjust-section">
        <label class="adjust-section-title">切片</label>
        <el-slider v-model="store.zIndex" :min="0" :max="store.zMax" :step="1" />
      </div>
    </section>

    <section class="side-card action-stack">
      <el-button :icon="Aim" @click="runSegmentation">执行三维分割</el-button>
      <el-button :icon="Warning" @click="runMetal">执行金属伪影检测</el-button>
      <el-button :icon="Picture" @click="store.exportMontage">保存多切片报告</el-button>
    </section>
  </aside>
</template>

<script setup>
import { computed } from 'vue'
import { Aim, Monitor, Picture, Search, Warning } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useMedicalRecordStore } from '../stores/medicalRecord'
import { useWorkstationStore } from '../stores/workstation'

const store = useWorkstationStore()
const record = useMedicalRecordStore()

const filterOptions = [
  { label: '高斯', value: 'gaussian' },
  { label: '中值', value: 'median' },
  { label: '不滤波', value: 'none' }
]
const resultOptions = [
  { label: '原图', value: 'normal' },
  { label: '边缘', value: 'edge' },
  { label: '阈值', value: 'threshold' }
]
const presets = computed(() => store.activeWindowPresets)
const wwModel = computed({
  get: () => store.ww,
  set: (value) => store.setWindowValue('ww', value)
})
const wlModel = computed({
  get: () => store.wl,
  set: (value) => store.setWindowValue('wl', value)
})
const modeOptions = [
  { label: '病历', value: 'database' },
  { label: '数据集', value: 'dataset' }
]
const intensityRangeText = computed(() => {
  const min = Number(store.volumeInfo?.intensityMin ?? store.volumeInfo?.min ?? 0)
  const max = Number(store.volumeInfo?.intensityMax ?? store.volumeInfo?.max ?? 0)
  return `${min.toFixed(1)}~${max.toFixed(1)}`
})

function statusText(row) {
  if (row.id === store.selectedCase?.id) return '已加载'
  if (row.hasArtifactMask) return '含伪影'
  const max = Math.max(...Object.values(row.probabilities || { low: 0 }))
  if (max >= 0.5) return '待复核'
  return '低风险'
}

function statusType(row) {
  const text = statusText(row)
  if (text === '已加载') return 'primary'
  if (text === '含伪影') return 'danger'
  if (text === '待复核') return 'warning'
  return 'success'
}

function caseRowClass({ row }) {
  return row.id === store.selectedCase?.id ? 'selected-case-row' : ''
}

function bodyPartText(value) {
  const normalized = String(value || '').toLowerCase()
  if (normalized === 'brain') return '脑部'
  if (normalized === 'lung') return '肺部'
  if (normalized === 'lumbar') return '腰椎'
  if (normalized === 'spine') return '脊柱'
  return value || ''
}

async function reloadCases() {
  store.page = 1
  await store.loadCases()
}

async function reloadRecords() {
  store.recordPage = 1
  try {
    await store.searchRecords()
  } catch {
    ElMessage.error('病历检索失败，请确认 PostgreSQL 已初始化')
  }
}

async function openRecord(recordId) {
  if (record.isDirty) {
    await ElMessageBox.confirm('当前病历草稿有未保存内容，切换病历前请确认是否继续。', '切换病历', {
      type: 'warning',
      confirmButtonText: '继续切换',
      cancelButtonText: '取消'
    })
  }
  await store.openRecordDebounced(recordId)
  ElMessage.success(`已打开病历 MR${recordId}`)
}

async function selectCase(caseId) {
  if (caseId === store.selectedCase?.id) return
  if (record.isDirty) {
    await ElMessageBox.confirm('当前病历草稿有未保存内容，切换病例前请确认是否继续。', '切换病例', {
      type: 'warning',
      confirmButtonText: '继续切换',
      cancelButtonText: '取消'
    })
  }
  await store.selectCaseDebounced(caseId)
}

function applyAutoWindow() {
  store.applyAutoWindow()
  ElMessage.success(`自动窗宽已应用：WW ${store.ww} / WL ${store.wl}`)
}

function toggleAutoCrop() {
  store.toggleAutoCrop()
  ElMessage.success(store.autoCropEnabled ? '自动裁剪已开启' : '自动裁剪已关闭')
}

function applyLumbarLayout() {
  store.applyLumbarLayout()
  ElMessage.success('已切换腰椎布局')
}

function resetLumbarDisplay() {
  store.resetLumbarDisplay()
  ElMessage.success('腰椎显示已重置')
}

async function runSegmentation() {
  await store.runSegmentation({ low: 200, high: 2800, openingRadius: 1, closingRadius: 2, minSize: 500 })
  ElMessage.success('三维分割完成')
}

async function runMetal() {
  await store.runMetal({ huLow: 600, huHigh: 3500, gradientThreshold: 80, openingRadius: 1, closingRadius: 2, minSize: 30 })
  ElMessage.success('金属伪影检测完成')
}
</script>

<style scoped>
.lumbar-pills {
  margin-top: 6px;
}

.lumbar-control-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
  margin-top: 8px;
}

.lumbar-control-grid .el-button {
  margin-left: 0;
}

.intensity-debug {
  display: grid;
  gap: 4px;
  margin-top: 8px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.35;
}

.record-study-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.record-study-cell span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
