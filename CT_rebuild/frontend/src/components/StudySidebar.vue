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
          <el-tag size="small" :type="store.volumeInfo?.missingOriginalCt ? 'danger' : (store.volumeInfo ? 'success' : 'info')">
            {{ store.volumeInfo?.missingOriginalCt ? '缺少原始CT' : (store.volumeInfo ? '已加载原始影像' : '等待加载') }}
          </el-tag>
          <el-tag v-if="store.volumeInfo" size="small" type="warning">{{ store.volumeTypeLabel }}</el-tag>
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
            <template #default="{ row }">{{ row.examOrders?.[0]?.itemName || '-' }}</template>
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

    <section v-if="store.activeModule !== 'patient'" class="side-card sequence-card">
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

    <section v-if="store.activeModule !== 'patient'" class="side-card image-adjust-card">
      <div class="card-title">图像调节</div>

      <div class="adjust-section">
        <label class="adjust-section-title">窗宽窗位</label>
        <div class="preset-pills">
          <button v-for="item in presets" :key="item.value" :class="{ active: store.windowPreset === item.value }" type="button" @click="store.applyWindowPreset(item.value)">
            {{ item.label }}
          </button>
        </div>
        <div class="window-status">
          <span v-for="line in store.dataStatusLines" :key="line">{{ line }}</span>
          <span v-if="store.spacingText">Spacing：{{ store.spacingText }} mm</span>
          <span v-if="store.volumeInfo?.spacingAwareMpr">等比例 MPR</span>
        </div>
        <div class="adjust-actions">
          <button type="button" :class="{ active: store.autoWindowEnabled }" @click="store.toggleAutoWindow">自动窗宽</button>
          <button type="button" :class="{ active: store.autoCropEnabled }" @click="store.toggleAutoCrop">自动裁剪</button>
          <button v-if="store.isLumbarStudy" type="button" :class="{ active: store.viewerLayoutMode === 'masterDetail' }" @click="store.applySpineLayout">腰椎布局</button>
          <button v-if="store.isLumbarStudy" type="button" @click="store.resetSpineView">重置腰椎</button>
        </div>
        <div class="control-grid">
          <el-input-number v-model="wwModel" :min="1" :max="5000" :step="10" />
          <el-input-number v-model="wlModel" :min="-1500" :max="3000" :step="10" />
        </div>
        <div class="slider-control">
          <el-slider v-model="wwModel" :min="1" :max="5000" :step="10" />
          <el-slider v-model="wlModel" :min="-1500" :max="3000" :step="10" />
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

    <section v-if="store.activeModule !== 'patient'" class="side-card action-stack">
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

async function runSegmentation() {
  await store.runSegmentation({ low: 200, high: 2800, openingRadius: 1, closingRadius: 2, minSize: 500 })
  ElMessage.success('三维分割完成')
}

async function runMetal() {
  await store.runMetal({ huLow: 600, huHigh: 3500, gradientThreshold: 80, openingRadius: 1, closingRadius: 2, minSize: 30 })
  ElMessage.success('金属伪影检测完成')
}
</script>
