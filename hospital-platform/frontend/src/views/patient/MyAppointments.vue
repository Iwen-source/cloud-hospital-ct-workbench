<template>
  <div class="my-appointments">
    <h2 class="page-title">我的预约</h2>

    <div class="summary-strip">
      <div class="summary-item">
        <span class="summary-value">{{ statusCount('WAITING') }}</span>
        <span class="summary-label">待就诊</span>
      </div>
      <div class="summary-item">
        <span class="summary-value">{{ statusCount('FINISHED') }}</span>
        <span class="summary-label">已完成</span>
      </div>
      <div class="summary-item">
        <span class="summary-value">{{ total }}</span>
        <span class="summary-label">预约总数</span>
      </div>
      <div class="summary-tip">就诊前一天 18:00 前可自助取消，逾期请到院办理。</div>
    </div>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>预约记录</span>
          <el-button type="primary" size="small" @click="$router.push('/patient/book')">+ 预约挂号</el-button>
        </div>
      </template>

      <el-table :data="appointments" stripe v-loading="loading" empty-text="暂无预约记录">
        <el-table-column prop="appointmentNo" label="预约号" min-width="170" />
        <el-table-column prop="doctorName" label="医生" min-width="90" />
        <el-table-column prop="deptName" label="科室" min-width="110" />
        <el-table-column prop="workDate" label="就诊日期" min-width="120" />
        <el-table-column prop="timeSlot" label="时段" width="90">
          <template #default="{ row }">
            {{ row.timeSlot === 'MORNING' ? '上午' : row.timeSlot === 'AFTERNOON' ? '下午' : (row.timeSlot || '—') }}
          </template>
        </el-table-column>
        <el-table-column prop="visitNumber" label="就诊序号" width="100" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">
              {{ statusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="bookedAt" label="预约时间" min-width="160" />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'WAITING'"
              type="danger"
              size="small"
              @click="handleCancel(row)"
            >
              取消
            </el-button>
            <span v-else class="muted-dash">—</span>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top: 16px; text-align: right">
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMyAppointments, cancelAppointment } from '../../api/appointment'
import type { Appointment } from '../../types'

const loading = ref(false)
const appointments = ref<Appointment[]>([])
const page = ref(1)
const size = ref(10)
const total = ref(0)

function statusTag(status: string) {
  const map: Record<string, string> = { WAITING: 'warning', DOCTORING: 'primary', FINISHED: 'success', CANCELLED: 'info' }
  return map[status] || 'info'
}

function statusText(status: string) {
  const map: Record<string, string> = { WAITING: '待就诊', DOCTORING: '就诊中', FINISHED: '已完成', CANCELLED: '已取消' }
  return map[status] || status
}

function statusCount(status: string) {
  return appointments.value.filter(item => item.status === status).length
}

async function loadData() {
  loading.value = true
  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    const res = await getMyAppointments(userInfo.userId || '1')
    appointments.value = res.data?.content || []
    total.value = res.data?.total || 0
  } catch (err) {
    console.error(err)
  } finally {
    loading.value = false
  }
}

async function handleCancel(row: Appointment) {
  try {
    await ElMessageBox.confirm('确定要取消该预约吗？', '取消确认', {
      confirmButtonText: '确定',
      cancelButtonText: '再想想',
      type: 'warning'
    })
    await cancelAppointment(String(row.appointmentId))
    ElMessage.success('预约已取消')
    loadData()
  } catch {
    // cancelled by user
  }
}

onMounted(loadData)
</script>

<style scoped>
.my-appointments {
  max-width: 1200px;
}
.summary-strip {
  display: flex;
  align-items: center;
  gap: 32px;
  padding: 16px 22px;
  margin-bottom: 20px;
  border-radius: var(--radius-lg, 14px);
  background: linear-gradient(120deg, rgba(0, 119, 182, 0.06), rgba(72, 202, 228, 0.1));
  border: 1px solid rgba(0, 150, 199, 0.12);
}
.summary-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.summary-value {
  font-size: 22px;
  font-weight: 700;
  color: var(--primary);
  line-height: 1.1;
}
.summary-label {
  font-size: 12px;
  color: var(--text-secondary);
}
.summary-tip {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-secondary);
}
.muted-dash { color: var(--text-muted); }
</style>
