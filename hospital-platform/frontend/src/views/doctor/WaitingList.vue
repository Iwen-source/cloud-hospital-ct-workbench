<template>
  <div class="waiting-list">
    <h2 class="page-title">待诊列表</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>待诊患者</span>
          <el-button type="primary" size="small" @click="loadData">
            <el-icon><Refresh /></el-icon> 刷新
          </el-button>
        </div>
      </template>

      <el-table :data="waitingList" stripe v-loading="loading" empty-text="暂无待诊患者">
        <el-table-column type="index" label="序号" width="60" />
        <el-table-column prop="patientName" label="患者姓名" min-width="120" />
        <el-table-column prop="visitNumber" label="就诊序号" width="100" />
        <el-table-column prop="sourceType" label="来源" width="100">
          <template #default="{ row }">
            <el-tag :type="row.sourceType === 'ONLINE' ? 'success' : 'warning'" size="small">
              {{ row.sourceType === 'ONLINE' ? '线上' : '线下' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="workDate" label="就诊日期" min-width="110" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="bookedAt" label="挂号时间" min-width="160" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button
              type="primary"
              size="small"
              :disabled="row.status !== 'WAITING'"
              @click="handleCall(row)"
            >
              叫号
            </el-button>
            <el-button
              type="success"
              size="small"
              @click="startConsult(row)"
            >
              接诊
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 叫号确认 -->
    <el-dialog v-model="callDialog.visible" title="叫号确认" width="400px">
      <p>是否叫号患者 <strong>{{ callDialog.patient?.patientName }}</strong>（就诊序号：{{ callDialog.patient?.visitNumber }}）？</p>
      <template #footer>
        <el-button @click="callDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="callingLoading" @click="confirmCall">确认叫号</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getWaitingList, callPatient } from '../../api/appointment'
import type { WaitingPatient } from '../../types'

const router = useRouter()
const loading = ref(false)
const callingLoading = ref(false)
const waitingList = ref<WaitingPatient[]>([])

const callDialog = reactive({
  visible: false,
  patient: null as WaitingPatient | null
})

function statusTag(status: string) {
  const map: Record<string, string> = { WAITING: 'warning', DOCTORING: 'primary', FINISHED: 'success', SKIP: 'info' }
  return map[status] || 'info'
}

function statusText(status: string) {
  const map: Record<string, string> = { WAITING: '待诊', DOCTORING: '叫号中', FINISHED: '已完成', SKIP: '已跳过' }
  return map[status] || status
}

async function loadData() {
  loading.value = true
  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    const res = await getWaitingList(userInfo.doctorId || 1)
    waitingList.value = res.data || []
  } catch (err) {
    console.error(err)
  } finally {
    loading.value = false
  }
}

function handleCall(patient: WaitingPatient) {
  callDialog.patient = patient
  callDialog.visible = true
}

async function confirmCall() {
  if (!callDialog.patient) return
  callingLoading.value = true
  try {
    await callPatient({
      scheduleId: callDialog.patient.scheduleId,
      appointmentId: callDialog.patient.appointmentId
    })
    ElMessage.success(`已叫号：${callDialog.patient.patientName}`)
    callDialog.visible = false
    const idx = waitingList.value.findIndex(p => p.appointmentId === callDialog.patient!.appointmentId)
    if (idx !== -1) waitingList.value[idx].status = 'DOCTORING'
  } catch (err) {
    console.error(err)
  } finally {
    callingLoading.value = false
  }
}

function startConsult(patient: WaitingPatient) {
  router.push({
    path: `/doctor/consultation/${patient.appointmentId}`,
    query: { patientName: patient.patientName, patientId: patient.patientId }
  })
}

onMounted(loadData)
</script>

<style scoped>
.waiting-list {
  max-width: 1200px;
}
</style>
