<template>
  <div class="physician-patient" v-loading="loading">
    <h2 class="page-title">患者查看</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <div>
            <el-radio-group v-model="viewMode" @change="loadPatients" style="margin-right: 16px">
              <el-radio-button value="waiting">待诊患者</el-radio-button>
              <el-radio-button value="all">所有患者</el-radio-button>
            </el-radio-group>
          </div>
          <div>
            <el-input v-model="searchKeyword" placeholder="搜索患者姓名" style="width: 200px; margin-right: 10px" clearable />
            <el-button type="primary" :icon="Refresh" @click="loadPatients">刷新</el-button>
          </div>
        </div>
      </template>

      <div v-if="viewMode === 'waiting'" class="list-hint">
        今日待诊 {{ todayRows.length }} 人<template v-if="otherWaiting.length"> · 另有 {{ otherWaiting.length }} 人为非今日预约，可在「所有患者」查看</template>
      </div>

      <el-table :data="filteredPatients" stripe empty-text="暂无患者">
        <el-table-column prop="visitNumber" label="序号" width="70" align="center" />
        <el-table-column label="患者" min-width="150">
          <template #default="{ row }">
            <div class="patient-cell">
              <span class="patient-name">{{ row.patientName }}</span>
              <span class="patient-meta">{{ row.gender || '-' }} · {{ row.age ? row.age + '岁' : '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="appointmentId" label="挂号单号" min-width="130">
          <template #default="{ row }">
            <span class="appointment-code">#{{ String(row.appointmentId || '').slice(-6) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="workDate" label="就诊日期" min-width="120" />
        <el-table-column prop="sourceType" label="来源" width="90">
          <template #default="{ row }">
            <el-tag :type="row.sourceType === 'ONLINE' ? 'success' : 'warning'" size="small" effect="plain">
              {{ row.sourceType === 'ONLINE' ? '线上' : '线下' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="280">
          <template #default="{ row }">
            <el-button type="warning" size="small" :loading="callingId === row.appointmentId" @click="handleCall(row)" v-if="canCall(row.status)">叫号</el-button>
            <el-button type="primary" size="small" @click="viewRecord(row)">查看病历</el-button>
            <el-button
              v-if="row.imagingEntryType !== 'NONE'"
              type="success"
              size="small"
              @click="viewImaging(row)"
            >{{ imagingButtonText(row) }}</el-button>
            <el-tooltip v-else content="本次就诊暂无影像">
              <el-tag size="small" type="info" effect="plain">暂无影像</el-tag>
            </el-tooltip>
            <div v-if="row.imagingEntryType === 'HISTORICAL'" class="history-imaging-hint">
              历史影像 {{ row.historicalStudyCount }}项 · 最近 {{ row.latestHistoricalStudyDate || '-' }} {{ row.latestHistoricalBodyPart || '' }}
            </div>
            <el-button type="success" size="small" @click="startConsultation(row)" v-if="canStart(row.status)">开始问诊</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getWaitingList, getAllPatientList, callPatient } from '../../api/appointment'
import { backend as ctBackend } from '../../features/ct/api/client'
import { useUserStore } from '../../stores/user'

const router = useRouter()
const userStore = useUserStore()
const loading = ref(false)
const callingId = ref('')
const searchKeyword = ref('')
const viewMode = ref('waiting')
const patients = ref<any[]>([])

function todayKey() {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

const todayRows = computed(() => patients.value.filter(p => String(p.workDate || '').slice(0, 10) === todayKey()))
const otherWaiting = computed(() => patients.value.filter(p => String(p.workDate || '').slice(0, 10) !== todayKey()))

const filteredPatients = computed(() => {
  const base = viewMode.value === 'waiting' ? todayRows.value : patients.value
  if (!searchKeyword.value) return base
  const keyword = searchKeyword.value.toLowerCase()
  return base.filter(p => p.patientName?.toLowerCase().includes(keyword))
})

function getStatusType(status: string) {
  const map: Record<string, string> = {
    'WAITING': 'info',
    'DOCTORING': 'warning',
    'CALLED': 'primary',
    'FINISHED': 'success',
    'CANCELLED': 'info',
    'SKIP': 'danger'
  }
  return map[status] || 'info'
}

function getStatusText(status: string) {
  const map: Record<string, string> = {
    'WAITING': '等待中',
    'DOCTORING': '问诊中',
    'CALLED': '已叫号',
    'FINISHED': '已完成',
    'CANCELLED': '已取消',
    'SKIP': '已过号'
  }
  return map[status] || status
}

function canStart(status: string) {
  return status === 'CALLED'
}

function canCall(status: string) {
  return status === 'WAITING'
}

async function handleCall(row: any) {
  callingId.value = row.appointmentId
  try {
    await callPatient({ scheduleId: row.scheduleId, appointmentId: row.appointmentId })
    ElMessage.success(`已叫号：${row.patientName}`)
    router.push({
      path: '/physician/medical-record',
      query: {
        appointmentId: row.appointmentId,
        patientName: row.patientName,
        patientId: row.patientId,
        gender: row.gender,
        age: row.age,
        deptName: row.deptName,
        doctorName: row.doctorName,
        workDate: row.workDate
      }
    })
  } catch (err) {
    console.error('叫号失败:', err)
  } finally {
    callingId.value = ''
  }
}

async function loadPatients() {
  loading.value = true
  try {
    const doctorId = userStore.userInfo?.userId
    if (doctorId) {
      let baseRows: any[] = []
      if (viewMode.value === 'all') {
        const res = await getAllPatientList(doctorId)
        baseRows = res?.data || []
      } else {
        const res = await getWaitingList(doctorId)
        baseRows = res?.data || []
      }
      const rowsWithImaging = await attachImagingInfo(baseRows)
      const boundRows = await loadBoundImagingPatients(doctorId)
      patients.value = mergePatientRows(rowsWithImaging, boundRows)
    }
  } catch (error) {
    console.error('加载患者列表失败:', error)
  } finally {
    loading.value = false
  }
}

async function attachImagingInfo(rows: any[]) {
  const uniquePatientIds = Array.from(new Set(rows.map(row => row.patientId).filter(Boolean)))
  const imagingMap = new Map()
  await Promise.all(uniquePatientIds.map(async (patientId) => {
    try {
      const row = rows.find(item => String(item.patientId) === String(patientId)) || {}
      const res = await ctBackend.get('/workbench/imaging-availability', {
        params: {
          patientId,
          appointmentId: row.appointmentId || undefined,
          recordId: row.recordId || row.medicalRecordId || undefined
        }
      })
      const data = res?.data?.data || res?.data || {}
      imagingMap.set(String(patientId), data)
    } catch (error) {
      imagingMap.set(String(patientId), { hasImaging: false })
    }
  }))
  return rows.map(row => {
    const imaging = imagingMap.get(String(row.patientId)) || {}
    const entryStudy = imaging.entryStudy || imaging.latestCurrentStudy || imaging.latestHistoricalStudy || {}
    const hasCtImage = Boolean(imaging.hasCtImage || imaging.hasImage || imaging.hasImaging)
    return {
      ...row,
      hasImaging: hasCtImage,
      hasCtImage,
      hasImage: hasCtImage,
      imagingEntryType: imaging.imagingEntryType || 'NONE',
      hasCurrentVisitImaging: Boolean(imaging.hasCurrentVisitImaging),
      currentStudyCount: imaging.currentStudyCount || 0,
      hasHistoricalImaging: Boolean(imaging.hasHistoricalImaging),
      historicalStudyCount: imaging.historicalStudyCount || 0,
      latestHistoricalStudyDate: imaging.latestHistoricalStudyDate,
      latestHistoricalBodyPart: imaging.latestHistoricalBodyPart,
      imagingStudyId: entryStudy.imagingStudyId || entryStudy.studyId,
      studyId: entryStudy.studyId || entryStudy.imagingStudyId,
      bodyPart: entryStudy.bodyPart,
      modality: entryStudy.modality,
      ctSourceType: entryStudy.sourceType,
      imaging: {
        ...entryStudy,
        ...imaging,
        recordId: entryStudy.recordId,
        appointmentId: entryStudy.appointmentId,
        examOrderId: entryStudy.examOrderId,
        sourceType: entryStudy.sourceType,
        bodyPart: entryStudy.bodyPart
      }
    }
  })
}

async function loadBoundImagingPatients(doctorId?: string | number) {
  const requestRows = async (withDoctor: boolean) => {
    const size = 100
    const records: any[] = []
    let page = 1
    while (true) {
      const params: Record<string, any> = { page, size }
      if (withDoctor && doctorId) {
        params.doctorId = doctorId
      }
      const res = await ctBackend.get('/workbench/records/search', { params })
      const data = res?.data?.data || res?.data || {}
      const items = Array.isArray(data.items) ? data.items : []
      records.push(...items)
      const total = Number(data.total ?? data.totalElements ?? records.length)
      if (!items.length || records.length >= total || items.length < size) {
        break
      }
      page += 1
    }
    return records
  }

  try {
    let records = await requestRows(Boolean(doctorId))
    if (!records.length && doctorId) {
      records = await requestRows(false)
    }
    return records
      .map(record => mapWorkbenchRecordToPatientRow(record))
      .filter(Boolean)
  } catch (error) {
    console.warn('加载 CT 影像绑定患者失败:', error)
    return []
  }
}

function mapWorkbenchRecordToPatientRow(record: any) {
  const study = record?.latestStudy || record?.imagingStudies?.[0]
  if (!record?.patientId || !study?.studyId) {
    return null
  }
  return {
    appointmentId: record.appointmentId,
    recordId: record.recordId,
    medicalRecordId: record.recordId,
    patientId: record.patientId,
    patientName: record.patientName,
    doctorId: record.doctorId,
    doctorName: record.doctorName,
    status: 'FINISHED',
    workDate: formatDate(record.updatedAt || record.createdAt),
    bookedAt: record.createdAt || record.updatedAt || '',
    visitNumber: '-',
    sourceType: 'ONLINE',
    hasImaging: true,
    hasCtImage: true,
    hasImage: true,
    imagingStudyId: study.imagingStudyId || study.studyId,
    studyId: study.studyId || study.imagingStudyId,
    bodyPart: study.bodyPart,
    modality: study.modality,
    ctSourceType: study.sourceType,
    studyPath: study.studyPath,
    filePath: study.filePath,
    imaging: {
      ...study,
      hasImaging: true,
      hasCtImage: true,
      hasImage: true,
      recordId: record.recordId,
      appointmentId: record.appointmentId,
      patientId: record.patientId,
      patientName: record.patientName
    }
  }
}

function mergePatientRows(baseRows: any[], imagingRows: any[]) {
  const merged = new Map<string, any>()
  const keyOf = (row: any) => String(row.appointmentId || row.recordId || row.patientId || Math.random())
  baseRows.forEach(row => merged.set(keyOf(row), row))
  imagingRows.forEach(row => {
    const key = keyOf(row)
    if (merged.has(key)) {
      merged.set(key, { ...row, ...merged.get(key), ...pickImagingFields(row) })
      return
    }
    merged.set(key, row)
  })
  return Array.from(merged.values())
}

function pickImagingFields(row: any) {
  return {
    hasImaging: row.hasImaging,
    hasCtImage: row.hasCtImage,
    hasImage: row.hasImage,
    imagingStudyId: row.imagingStudyId,
    studyId: row.studyId,
    imagingEntryType: row.imagingEntryType,
    hasCurrentVisitImaging: row.hasCurrentVisitImaging,
    currentStudyCount: row.currentStudyCount,
    hasHistoricalImaging: row.hasHistoricalImaging,
    historicalStudyCount: row.historicalStudyCount,
    latestHistoricalStudyDate: row.latestHistoricalStudyDate,
    latestHistoricalBodyPart: row.latestHistoricalBodyPart,
    bodyPart: row.bodyPart,
    modality: row.modality,
    ctSourceType: row.ctSourceType,
    studyPath: row.studyPath,
    filePath: row.filePath,
    imaging: row.imaging
  }
}

function imagingButtonText(row: any) {
  if (row.imagingEntryType === 'CURRENT_VISIT') return '查看影像'
  if (row.imagingEntryType === 'EXTERNAL') return '查看外院影像'
  if (row.imagingEntryType === 'HISTORICAL') return '查看历史影像'
  return '暂无影像'
}

function formatDate(value?: string) {
  return value ? String(value).slice(0, 10) : ''
}

function viewRecord(row: any) {
  router.push({
    path: '/physician/medical-record',
    query: {
      appointmentId: row.appointmentId,
      recordId: row.recordId || row.medicalRecordId,
      medicalRecordId: row.medicalRecordId || row.recordId,
      patientName: row.patientName,
      patientId: row.patientId,
      gender: row.gender,
      age: row.age,
      deptName: row.deptName,
      doctorName: row.doctorName,
      workDate: row.workDate
    }
  })
}

function viewImaging(row: any) {
  const imaging = row.imaging || {}
  const study = imaging.entryStudy || imaging.latestCurrentStudy || imaging.latestHistoricalStudy || imaging
  const studyId = study.studyId || study.imagingStudyId || row.studyId || row.imagingStudyId
  if (!studyId) {
    ElMessage.warning('该患者影像暂不可用')
    return
  }
  router.push({
    path: '/doctor/ct-workbench',
    query: {
      patientId: row.patientId,
      appointmentId: row.appointmentId,
      recordId: study.recordId || row.recordId || row.medicalRecordId,
      medicalRecordId: study.recordId || row.medicalRecordId || row.recordId,
      studyId,
      imagingStudyId: studyId,
      examOrderId: study.examOrderId,
      sourceType: study.sourceType || row.ctSourceType || 'dicom',
      bodyPart: study.bodyPart || row.bodyPart || '',
      entryType: row.imagingEntryType || imaging.imagingEntryType || 'CURRENT_VISIT',
      from: '/physician/patient'
    }
  })
}

function startConsultation(row: any) {
  router.push({
    path: '/physician/medical-record',
    query: {
      appointmentId: row.appointmentId,
      recordId: row.recordId || row.medicalRecordId,
      medicalRecordId: row.medicalRecordId || row.recordId,
      patientName: row.patientName,
      patientId: row.patientId,
      gender: row.gender,
      age: row.age,
      deptName: row.deptName,
      doctorName: row.doctorName,
      workDate: row.workDate
    }
  })
}

onMounted(() => {
  loadPatients()
})
</script>

<style scoped>
.physician-patient { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.history-imaging-hint {
  margin-top: 6px;
  color: #64748b;
  font-size: 12px;
}
.list-hint {
  margin-bottom: 12px;
  padding: 8px 14px;
  border-radius: var(--radius-md);
  background: rgba(0, 150, 199, 0.07);
  color: var(--text-secondary);
  font-size: 13px;
}
.patient-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.patient-name {
  font-weight: 600;
  color: var(--text-primary);
}
.patient-meta {
  font-size: 12px;
  color: var(--text-secondary);
}
.appointment-code {
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 12px;
  color: var(--text-secondary);
  background: var(--bg-subtle, #f4f8fb);
  padding: 2px 8px;
  border-radius: 999px;
}
</style>
    imagingEntryType: 'CURRENT_VISIT',
    hasCurrentVisitImaging: true,
    currentStudyCount: 1,
    hasHistoricalImaging: false,
    historicalStudyCount: 0,
