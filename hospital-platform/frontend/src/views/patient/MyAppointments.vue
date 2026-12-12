<template>
  <div class="my-appointments">
    <h2 class="page-title">我的预约</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>预约记录</span>
          <el-button type="primary" size="small" @click="$router.push('/patient/book')">+ 预约挂号</el-button>
        </div>
      </template>

      <el-table :data="appointments" stripe v-loading="loading" empty-text="暂无预约记录">
        <el-table-column prop="appointmentNo" label="预约号" width="140" />
        <el-table-column prop="doctorName" label="医生" width="100" />
        <el-table-column prop="deptName" label="科室" width="120" />
        <el-table-column prop="workDate" label="就诊日期" width="120" />
        <el-table-column prop="timeSlot" label="时段" width="100">
          <template #default="{ row }">
            {{ row.timeSlot === 'MORNING' ? '上午' : row.timeSlot === 'AFTERNOON' ? '下午' : row.timeSlot }}
          </template>
        </el-table-column>
        <el-table-column prop="visitNumber" label="就诊序号" width="90" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">
              {{ statusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="bookedAt" label="预约时间" width="160" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              type="danger"
              size="small"
              :disabled="row.status !== 'WAITING'"
              @click="handleCancel(row)"
            >
              取消
            </el-button>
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
</style>
