<template>
  <div class="admin-dashboard">
    <h2 class="page-title">管理控制台</h2>

    <el-row :gutter="20" class="stat-row">
      <el-col :xs="12" :sm="6">
        <div class="stat-card blue">
          <div class="stat-value">{{ formatStat(stats.doctorCount) }}</div>
          <div class="stat-label">医生总数</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card green">
          <div class="stat-value">{{ formatStat(stats.scheduleCount) }}</div>
          <div class="stat-label">今日排班</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card orange">
          <div class="stat-value">{{ formatStat(stats.drugCount) }}</div>
          <div class="stat-label">药品总数</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card purple">
          <div class="stat-value">{{ formatStat(stats.appointmentCount) }}</div>
          <div class="stat-label">今日预约</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :span="24" :lg="16">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <span>快捷操作</span>
          </template>
          <div class="action-grid">
            <div class="action-item" @click="$router.push('/admin/schedules')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0077b6, #023e8a);"><el-icon><Calendar /></el-icon></div>
              <span>排班管理</span>
            </div>
            <div class="action-item" @click="$router.push('/admin/drugs')">
              <div class="action-icon" style="background: linear-gradient(135deg, #00b4d8, #0077b6);"><el-icon><Medal /></el-icon></div>
              <span>药品管理</span>
            </div>
            <div class="action-item" @click="$router.push('/admin/doctors')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0096c7, #0077b6);"><el-icon><User /></el-icon></div>
              <span>医生管理</span>
            </div>
            <div class="action-item" @click="$router.push('/admin/schedules')">
              <div class="action-icon" style="background: linear-gradient(135deg, #48cae4, #0096c7);"><el-icon><DataBoard /></el-icon></div>
              <span>排班概览</span>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="24" :lg="8">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <span>系统信息</span>
          </template>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="系统名称">智慧医院管理系统</el-descriptions-item>
            <el-descriptions-item label="系统版本">v1.0.0</el-descriptions-item>
            <el-descriptions-item label="后端服务">待部署</el-descriptions-item>
            <el-descriptions-item label="前端框架">Vue 3 + Element Plus</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { Calendar, DataBoard, Medal, User } from '@element-plus/icons-vue'
import { getAdminDashboardStats } from '../../api/admin'

const stats = reactive({
  doctorCount: null as number | null,
  scheduleCount: null as number | null,
  drugCount: null as number | null,
  appointmentCount: null as number | null
})

function getTodayText() {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function toStatValue(value: unknown) {
  if (typeof value === 'number' && Number.isFinite(value)) {
    return value
  }
  if (typeof value === 'string' && value.trim() !== '') {
    const parsed = Number(value)
    return Number.isFinite(parsed) ? parsed : null
  }
  return null
}

function formatStat(value: number | null) {
  return value === null ? '--' : value
}

async function loadStats() {
  try {
    const res = await getAdminDashboardStats(getTodayText())
    const data = res.data
    stats.doctorCount = toStatValue(data?.doctorCount)
    stats.scheduleCount = toStatValue(data?.todayScheduleCount)
    stats.drugCount = toStatValue(data?.drugCount)
    stats.appointmentCount = toStatValue(data?.todayAppointmentCount)
  } catch (err) {
    console.error(err)
    stats.doctorCount = null
    stats.scheduleCount = null
    stats.drugCount = null
    stats.appointmentCount = null
    ElMessage.error('控制台统计加载失败，请检查后端服务')
  }
}

onMounted(loadStats)
</script>

<style scoped>
.stat-row { margin-bottom: 24px; }
.action-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}
.action-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 20px 12px;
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
  width: 48px; height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 24px;
}
.action-item span { font-size: 14px; font-weight: 500; color: var(--text-primary); }
</style>
