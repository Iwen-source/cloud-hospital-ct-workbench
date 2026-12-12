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
              <div class="action-text">
                <span class="action-title">排班管理</span>
                <span class="action-desc">新增、调整与停用医生排班</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="action-item" @click="$router.push('/admin/drugs')">
              <div class="action-icon" style="background: linear-gradient(135deg, #00b4d8, #0077b6);"><el-icon><Medal /></el-icon></div>
              <div class="action-text">
                <span class="action-title">药品管理</span>
                <span class="action-desc">药品目录、价格与库存</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="action-item" @click="$router.push('/admin/doctors')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0096c7, #0077b6);"><el-icon><User /></el-icon></div>
              <div class="action-text">
                <span class="action-title">医生管理</span>
                <span class="action-desc">医生账号、职称与出诊科室</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="action-item" @click="$router.push('/admin/schedules')">
              <div class="action-icon" style="background: linear-gradient(135deg, #48cae4, #0096c7);"><el-icon><DataBoard /></el-icon></div>
              <div class="action-text">
                <span class="action-title">排班概览</span>
                <span class="action-desc">按日期查看号源与余量</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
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
            <el-descriptions-item label="后端服务">微服务架构（Nacos 注册 · 网关路由）</el-descriptions-item>
            <el-descriptions-item label="前端框架">Vue 3 + Element Plus</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="bottom-row">
      <el-col :span="24">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <span>今日排班概览</span>
            <el-button text type="primary" size="small" @click="$router.push('/admin/schedules')">前往排班管理 →</el-button>
          </template>
          <el-table :data="todaySchedules" stripe style="width: 100%" v-loading="scheduleLoading" empty-text="今日暂无排班">
            <el-table-column prop="doctorName" label="医生" min-width="110" />
            <el-table-column prop="doctorTitle" label="职称" min-width="120" />
            <el-table-column prop="deptName" label="科室" min-width="130" />
            <el-table-column prop="timeSlotDesc" label="时段" width="90" />
            <el-table-column prop="registName" label="号别" min-width="110" />
            <el-table-column label="号源" min-width="140">
              <template #default="{ row }">
                <span class="quota-text">剩余 {{ row.remainQuota }} / 共 {{ row.totalQuota }}</span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowRight, Calendar, DataBoard, Medal, User } from '@element-plus/icons-vue'
import { getAdminDashboardStats } from '../../api/admin'
import { getScheduleList } from '../../api/appointment'

const stats = reactive({
  doctorCount: null as number | null,
  scheduleCount: null as number | null,
  drugCount: null as number | null,
  appointmentCount: null as number | null
})

const scheduleLoading = ref(false)
const schedules = ref<any[]>([])
const slotOrder: Record<string, number> = { MORNING: 0, AFTERNOON: 1, EVENING: 2 }
const todaySchedules = computed(() =>
  schedules.value
    .filter(item => String(item.workDate || '').slice(0, 10) === getTodayText())
    .sort((a, b) => (slotOrder[a.timeSlot] ?? 9) - (slotOrder[b.timeSlot] ?? 9))
)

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

async function loadSchedules() {
  scheduleLoading.value = true
  try {
    const res = await getScheduleList()
    const data: any = res.data
    schedules.value = Array.isArray(data) ? data : (data?.content || [])
  } catch (err) {
    console.error(err)
  } finally {
    scheduleLoading.value = false
  }
}

onMounted(() => {
  loadStats()
  loadSchedules()
})
</script>

<style scoped>
.stat-row { margin-bottom: 24px; }
.bottom-row { margin-top: 20px; }
.action-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}
.action-item {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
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
  width: 44px; height: 44px;
  flex: none;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 22px;
}
.action-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}
.action-title { font-size: 14px; font-weight: 600; color: var(--text-primary); }
.action-desc { font-size: 12px; color: var(--text-secondary); }
.action-arrow { color: var(--text-muted); transition: transform 0.2s, color 0.2s; }
.action-item:hover .action-arrow { transform: translateX(3px); color: var(--primary); }
.quota-text { color: var(--text-secondary); font-size: 13px; }
</style>
