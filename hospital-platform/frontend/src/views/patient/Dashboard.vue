<template>
  <div class="patient-dashboard">
    <h2 class="page-title">我的首页</h2>

    <el-row :gutter="20" class="stat-row">
      <el-col :xs="12" :sm="6">
        <div class="stat-card blue">
          <div class="stat-value">{{ appointmentCount }}</div>
          <div class="stat-label">我的预约</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card orange">
          <div class="stat-value">{{ pendingCount }}</div>
          <div class="stat-label">待就诊</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card teal">
          <div class="stat-value">{{ recordCount }}</div>
          <div class="stat-label">电子病历</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card green">
          <div class="stat-value">{{ completedCount }}</div>
          <div class="stat-label">已完成</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :span="24" :lg="6">
        <el-card shadow="never" class="dashboard-card quick-actions">
          <template #header>
            <span>快捷操作</span>
          </template>
          <div class="action-grid">
            <div class="action-item" @click="$router.push('/patient/book')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0077b6, #023e8a);">
                <el-icon><Calendar /></el-icon>
              </div>
              <span>预约挂号</span>
            </div>
            <div class="action-item" @click="$router.push('/patient/appointments')">
              <div class="action-icon" style="background: linear-gradient(135deg, #00b4d8, #0077b6);">
                <el-icon><List /></el-icon>
              </div>
              <span>我的预约</span>
            </div>
            <div class="action-item" @click="$router.push('/patient/records')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0096c7, #0077b6);">
                <el-icon><Document /></el-icon>
              </div>
              <span>电子病历</span>
            </div>
            <div class="action-item" @click="$router.push('/patient/book')">
              <div class="action-icon" style="background: linear-gradient(135deg, #48cae4, #0096c7);">
                <el-icon><ChatDotRound /></el-icon>
              </div>
              <span>AI导诊挂号</span>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="24" :lg="18">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <span>最近的预约</span>
            <el-button text type="primary" size="small" @click="$router.push('/patient/appointments')">查看全部 →</el-button>
          </template>
          <el-table :data="recentAppointments" stripe style="width: 100%" v-loading="loading" empty-text="暂无预约记录">
            <el-table-column prop="appointmentNo" label="预约号" width="140" />
            <el-table-column prop="doctorName" label="医生" width="100" />
            <el-table-column prop="deptName" label="科室" width="120" />
            <el-table-column prop="workDate" label="就诊日期" width="110" />
            <el-table-column prop="timeSlot" label="时段" width="80" />
            <el-table-column prop="status" label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)" size="small" effect="plain">
                  {{ statusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { getMyAppointments } from '../../api/appointment'
import type { Appointment } from '../../types'

const loading = ref(false)
const appointments = ref<Appointment[]>([])
const recentAppointments = computed(() => appointments.value.slice(0, 5))
const appointmentCount = computed(() => appointments.value.length)
const pendingCount = computed(() => appointments.value.filter(a => a.status === 'WAITING').length)
const completedCount = computed(() => appointments.value.filter(a => a.status === 'FINISHED' || a.status === 'DOCTORING').length)
const recordCount = ref(0)

function statusType(status: string) {
  const map: Record<string, string> = { WAITING: 'warning', DOCTORING: 'primary', FINISHED: 'success', CANCELLED: 'info' }
  return map[status] || 'info'
}
function statusLabel(status: string) {
  const map: Record<string, string> = { WAITING: '待就诊', DOCTORING: '就诊中', FINISHED: '已完成', CANCELLED: '已取消' }
  return map[status] || status
}

onMounted(async () => {
  loading.value = true
  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    const res = await getMyAppointments(userInfo.userId || '1')
    appointments.value = res.data?.content || []
    recordCount.value = appointments.value.filter(a => a.status === 'FINISHED').length
  } catch {} finally {
    loading.value = false
  }
})
</script>

<style scoped>
.stat-row { margin-bottom: 24px; }
.quick-actions { height: 100%; }
.action-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.action-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 16px 8px;
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all 0.2s;
  border: 1px solid var(--border-light);
  background: var(--bg-card);
}
.action-item:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
  border-color: var(--primary);
}
.action-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 22px;
}
.action-item span {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-primary);
}
</style>
