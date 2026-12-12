<template>
  <div class="registration-record" v-loading="loading">
    <h2 class="page-title">窗口退号</h2>

    <!-- 患者查询 -->
    <el-card shadow="hover" class="dashboard-card">
      <template #header><span>患者查询</span></template>
      <el-form :model="queryForm" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="手机号">
              <div style="display: flex; gap: 8px; width: 100%">
                <el-input v-model="queryForm.phone" placeholder="请输入手机号" style="flex: 1" />
                <el-button type="primary" @click="findPatient" :loading="finding">查询</el-button>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="患者姓名">
              <span>{{ patientInfo.patientName || '-' }}</span>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </el-card>

    <!-- 挂号记录 -->
    <el-card shadow="hover" class="dashboard-card" style="margin-top: 16px">
      <template #header><span>挂号记录</span></template>

      <el-table :data="records" stripe empty-text="暂无挂号记录">
        <el-table-column prop="appointmentId" label="挂号ID" width="120" />
        <el-table-column prop="doctorName" label="医生" width="100" />
        <el-table-column prop="deptName" label="科室" width="120" />
        <el-table-column prop="workDate" label="就诊日期" width="120" />
        <el-table-column label="挂号费" width="100">
          <template #default="{ row }">
            <span class="fee-text">¥{{ row.registMoney?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button 
              v-if="canRefund(row.status)" 
              type="danger" 
              size="small" 
              @click="handleRefund(row)"
            >
              退号
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 退号确认弹窗 -->
    <el-dialog v-model="refundDialogVisible" title="退号确认" width="500px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="挂号ID">{{ refundForm.appointmentId }}</el-descriptions-item>
        <el-descriptions-item label="患者姓名">{{ patientInfo.patientName }}</el-descriptions-item>
        <el-descriptions-item label="医生">{{ refundForm.doctorName }}</el-descriptions-item>
        <el-descriptions-item label="科室">{{ refundForm.deptName }}</el-descriptions-item>
        <el-descriptions-item label="就诊日期">{{ refundForm.workDate }}</el-descriptions-item>
        <el-descriptions-item label="挂号费">
          <span class="fee-text">¥{{ refundForm.registMoney?.toFixed(2) }}</span>
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="refundDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="refundLoading" @click="confirmRefund">确认退号</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const loading = ref(false)
const finding = ref(false)
const refundLoading = ref(false)
const patientId = ref('')
const records = ref<any[]>([])
const refundDialogVisible = ref(false)

const queryForm = reactive({
  phone: ''
})

const patientInfo = reactive({
  patientName: '',
  phone: '',
  idCardNo: ''
})

const refundForm = reactive({
  appointmentId: '',
  doctorName: '',
  deptName: '',
  workDate: '',
  registMoney: 0
})

function getStatusType(status: string) {
  const map: Record<string, string> = {
    'WAITING': 'warning',
    'CALLED': 'primary',
    'FINISHED': 'success',
    'CANCELLED': 'info'
  }
  return map[status] || 'info'
}

function getStatusText(status: string) {
  const map: Record<string, string> = {
    'WAITING': '等待中',
    'CALLED': '已叫号',
    'FINISHED': '已完成',
    'CANCELLED': '已取消'
  }
  return map[status] || status
}

function canRefund(status: string) {
  return ['WAITING', 'CALLED'].includes(status)
}

// 查询患者
async function findPatient() {
  if (!queryForm.phone) {
    ElMessage.warning('请输入手机号')
    return
  }
  finding.value = true
  try {
    const res = await request.get(`/auth-service/internal/patient/phone/${queryForm.phone}`)
    if (res?.data) {
      patientId.value = res.data.patientId
      patientInfo.patientName = res.data.patientName || ''
      patientInfo.phone = res.data.phone || ''
      patientInfo.idCardNo = res.data.idCardNo || ''
      ElMessage.success('患者查询成功')
      loadRecords()
    }
  } catch (error: any) {
    if (error?.response?.status === 404) {
      ElMessage.warning('患者不存在')
      patientId.value = ''
      records.value = []
    } else {
      console.error('查询患者失败:', error)
    }
  } finally {
    finding.value = false
  }
}

// 查询挂号记录
async function loadRecords() {
  if (!patientId.value) {
    records.value = []
    return
  }
  loading.value = true
  try {
    const res = await request.get('/appointment-service/booking/appointment', {
      params: { patientId: patientId.value }
    })
    records.value = res?.data?.content || res?.data || []
  } catch (error) {
    console.error('加载挂号记录失败:', error)
  } finally {
    loading.value = false
  }
}

function handleRefund(row: any) {
  refundForm.appointmentId = row.appointmentId
  refundForm.doctorName = row.doctorName
  refundForm.deptName = row.deptName
  refundForm.workDate = row.workDate
  refundForm.registMoney = row.registMoney
  refundDialogVisible.value = true
}

async function confirmRefund() {
  await ElMessageBox.confirm('确认退号？退号后号源将释放。', '提示', { type: 'warning' })
  
  refundLoading.value = true
  try {
    await request.put('/appointment-service/booking/cancel', {
      appointmentId: refundForm.appointmentId
    })
    ElMessage.success('退号成功')
    refundDialogVisible.value = false
    loadRecords()
  } catch (error) {
    console.error('退号失败:', error)
  } finally {
    refundLoading.value = false
  }
}

onMounted(() => {})
</script>

<style scoped>
.registration-record { max-width: 1200px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.fee-text { color: #f56c6c; font-weight: 600; }
</style>
