<template>
  <div class="check-results" v-loading="loading">
    <h2 class="page-title">检查结果</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>检查结果列表</span>
          <div class="header-actions">
            <el-button type="success" @click="enterCtWorkbench()">CT 影像工作台</el-button>
            <el-button type="primary" :icon="Refresh" @click="loadResults">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="results" stripe empty-text="暂无检查结果">
        <el-table-column prop="examOrderId" label="检查ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="requestDoctorName" label="开单医生" width="100" />
        <el-table-column prop="itemName" label="检查项目" width="150" />
        <el-table-column prop="examPosition" label="检查部位" width="120">
          <template #default="{ row }">{{ row.examPosition || row.bodyPart || '-' }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="检查结果" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.status === 'COMPLETED' ? (row.resultSummary || '-') : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="resultTime" label="完成时间" width="180" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button 
              type="success" 
              size="small" 
              @click="enterCtWorkbench(row)"
            >查看 CT</el-button>
            <el-button 
              type="primary" 
              size="small" 
              @click="viewResult(row)"
              :disabled="row.status !== 'COMPLETED'"
            >查看详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 结果详情弹窗 -->
    <el-dialog v-model="resultDialogVisible" title="检查结果详情" width="600px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="检查项目">{{ currentResult.itemName }}</el-descriptions-item>
        <el-descriptions-item label="检查部位">{{ currentResult.examPosition || currentResult.bodyPart || '-' }}</el-descriptions-item>
        <el-descriptions-item label="患者姓名">{{ currentResult.patientName }}</el-descriptions-item>
        <el-descriptions-item label="开单医生">{{ currentResult.requestDoctorName }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="getStatusType(currentResult.status)">{{ getStatusText(currentResult.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="费用">¥{{ currentResult.price?.toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ currentResult.orderedAt }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ currentResult.resultTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="检查结果" :span="2">{{ currentResult.resultSummary || '暂无结果' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ currentResult.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh } from '@element-plus/icons-vue'
import { getExamOrdersByRecordId } from '../../api/clinical'
import { backend as ctBackend } from '../../features/ct/api/client'
import { usePhysicianStore } from '../../stores/physician'

const physicianStore = usePhysicianStore()
const router = useRouter()
const loading = ref(false)
const results = ref<any[]>([])
const resultDialogVisible = ref(false)
const currentResult = ref<any>({})

function getStatusType(status: string) {
  const map: Record<string, string> = {
    'ORDERED': 'info',
    'IN_PROGRESS': 'warning',
    'COMPLETED': 'success',
    'CANCELLED': 'info'
  }
  return map[status] || 'info'
}

function getStatusText(status: string) {
  const map: Record<string, string> = {
    'ORDERED': '已开立',
    'IN_PROGRESS': '执行中',
    'COMPLETED': '已完成',
    'CANCELLED': '已作废'
  }
  return map[status] || status
}

async function loadResults() {
  loading.value = true
  try {
    const merged = new Map<string, any>()

    if (physicianStore.recordId) {
      const res = await getExamOrdersByRecordId(physicianStore.recordId)
      const payload = res?.data?.data || res?.data || {}
      const data = Array.isArray(payload) ? payload : payload.content || payload.records || []
      data
        .filter((item: any) => !item.examType || item.examType === 'IMAGING')
        .forEach((item: any) => merged.set(String(item.examOrderId), item))
    }

    const ctResults = await loadAllCtExamResults()
    ctResults.forEach((item: any) => {
      const key = String(item.examOrderId || `${item.recordId}-${item.studyId}`)
      merged.set(key, { ...(merged.get(key) || {}), ...item })
    })

    results.value = Array.from(merged.values()).sort((a, b) => {
      const left = Date.parse(b.resultTime || b.orderedAt || b.studyDate || '') || 0
      const right = Date.parse(a.resultTime || a.orderedAt || a.studyDate || '') || 0
      return left - right
    })
  } catch (error) {
    console.error('加载检查结果失败:', error)
  } finally {
    loading.value = false
  }
}

async function loadAllCtExamResults() {
  const size = 100
  const rows: any[] = []
  let page = 1
  while (true) {
    const res = await ctBackend.get('/workbench/records/search', { params: { page, size } })
    const data = res?.data?.data || res?.data || {}
    const items = Array.isArray(data.items) ? data.items : []
    rows.push(...items.flatMap(mapWorkbenchRecordToExamResults))
    const total = Number(data.total ?? data.totalElements ?? rows.length)
    if (!items.length || page * size >= total || items.length < size) {
      break
    }
    page += 1
  }
  return rows
}

function mapWorkbenchRecordToExamResults(record: any) {
  const studies = Array.isArray(record?.imagingStudies) ? record.imagingStudies : []
  const orders = Array.isArray(record?.examOrders) ? record.examOrders : []
  const orderById = new Map(orders.map((order: any) => [String(order.examOrderId), order]))

  return studies.map((study: any) => {
    const order = orderById.get(String(study.examOrderId)) || {}
    return {
      ...order,
      recordId: record.recordId,
      medicalRecordId: record.recordId,
      appointmentId: record.appointmentId,
      patientId: record.patientId || study.patientId,
      patientName: record.patientName,
      requestDoctorName: record.doctorName,
      doctorId: record.doctorId,
      examOrderId: study.examOrderId || order.examOrderId,
      itemName: order.itemName || study.studyDescription || formatCtItemName(study.bodyPart),
      examPosition: order.examPosition || study.bodyPart,
      bodyPart: study.bodyPart,
      status: order.status || study.status || 'COMPLETED',
      resultSummary: order.resultSummary || study.studyDescription || 'CT影像资料已上传至CT工作台，待医生结合影像审核。',
      resultTime: order.resultTime || study.studyDate,
      orderedAt: order.orderedAt || study.studyDate,
      studyDate: study.studyDate,
      studyId: study.studyId || study.imagingStudyId,
      imagingStudyId: study.imagingStudyId || study.studyId,
      sourceType: study.sourceType,
      filePath: study.baseImagePath || study.filePath || study.studyPath,
      studyPath: study.studyPath || study.baseImagePath || study.filePath,
      imagePath: study.baseImagePath || study.filePath || study.studyPath,
      imaging: {
        ...study,
        recordId: record.recordId,
        appointmentId: record.appointmentId,
        patientId: record.patientId || study.patientId,
        patientName: record.patientName
      }
    }
  })
}

function formatCtItemName(bodyPart?: string) {
  const part = String(bodyPart || '').toLowerCase()
  if (part.includes('brain') || part.includes('head') || part.includes('脑')) return '头颅CT平扫'
  if (part.includes('lung') || part.includes('chest') || part.includes('胸') || part.includes('肺')) return '胸部CT平扫'
  if (part.includes('lumbar') || part.includes('腰')) return '腰椎CT平扫'
  return 'CT检查'
}

function viewResult(row: any) {
  currentResult.value = row
  resultDialogVisible.value = true
}

function enterCtWorkbench(row?: any) {
  const imaging = row?.imaging || {}
  const studyId = imaging.studyId || imaging.imagingStudyId || row?.studyId || row?.imagingStudyId
  const imagePath = imaging.baseImagePath || imaging.filePath || imaging.studyPath || row?.imagePath || row?.filePath || row?.studyPath
  router.push({
    path: '/doctor/ct-workbench',
    query: {
      from: '/physician/check-results',
      ...(row?.patientId ? { patientId: row.patientId } : {}),
      ...(row?.patientName ? { patientName: row.patientName } : {}),
      ...(row?.appointmentId ? { appointmentId: row.appointmentId } : {}),
      ...(row?.recordId || physicianStore.recordId ? { recordId: row?.recordId || physicianStore.recordId } : {}),
      ...(row?.medicalRecordId || row?.recordId || physicianStore.recordId ? { medicalRecordId: row?.medicalRecordId || row?.recordId || physicianStore.recordId } : {}),
      ...(row?.examOrderId ? { examOrderId: row.examOrderId } : {}),
      ...(studyId ? { studyId, imagingStudyId: studyId } : {}),
      ...(imagePath ? { imagePath, studyPath: imaging.studyPath || row?.studyPath || imagePath } : {}),
      ...(imaging.sourceType || row?.sourceType ? { sourceType: imaging.sourceType || row.sourceType } : {}),
      ...(imaging.bodyPart || row?.bodyPart ? { bodyPart: imaging.bodyPart || row.bodyPart } : {})
    }
  })
}

onMounted(() => {
  loadResults()
})
</script>

<style scoped>
.check-results { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.header-actions { display: flex; align-items: center; gap: 8px; }
</style>
