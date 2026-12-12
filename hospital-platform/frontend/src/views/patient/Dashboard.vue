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
          <div class="action-list">
            <div class="action-item" @click="$router.push('/patient/book')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0077b6, #023e8a);">
                <el-icon><Calendar /></el-icon>
              </div>
              <div class="action-text">
                <span class="action-title">预约挂号</span>
                <span class="action-desc">按科室 / 医生选号</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="action-item" @click="$router.push('/patient/appointments')">
              <div class="action-icon" style="background: linear-gradient(135deg, #00b4d8, #0077b6);">
                <el-icon><List /></el-icon>
              </div>
              <div class="action-text">
                <span class="action-title">我的预约</span>
                <span class="action-desc">查看 / 取消预约</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="action-item" @click="$router.push('/patient/records')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0096c7, #0077b6);">
                <el-icon><Document /></el-icon>
              </div>
              <div class="action-text">
                <span class="action-title">电子病历</span>
                <span class="action-desc">诊断、处方与检查</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="action-item" @click="$router.push('/patient/book')">
              <div class="action-icon" style="background: linear-gradient(135deg, #48cae4, #0096c7);">
                <el-icon><ChatDotRound /></el-icon>
              </div>
              <div class="action-text">
                <span class="action-title">AI 导诊挂号</span>
                <span class="action-desc">描述症状推荐科室</span>
              </div>
              <el-icon class="action-arrow"><ArrowRight /></el-icon>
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
            <el-table-column prop="appointmentNo" label="预约号" min-width="150" />
            <el-table-column prop="doctorName" label="医生" min-width="90" />
            <el-table-column prop="deptName" label="科室" min-width="110" />
            <el-table-column prop="workDate" label="就诊日期" min-width="120" />
            <el-table-column prop="status" label="状态" min-width="90">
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

    <el-row :gutter="20" class="bottom-row">
      <el-col :span="24" :lg="14">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <span>最近病历</span>
            <el-button text type="primary" size="small" @click="$router.push('/patient/records')">查看全部 →</el-button>
          </template>
          <el-table :data="recentRecords" stripe style="width: 100%" v-loading="recordLoading" empty-text="暂无病历记录">
            <el-table-column prop="doctorName" label="接诊医生" min-width="100" />
            <el-table-column prop="diagnosis" label="诊断" min-width="220" show-overflow-tooltip />
            <el-table-column prop="createdAt" label="就诊时间" min-width="150">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button text type="primary" size="small" @click="openRecord(row)">详情</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :span="24" :lg="10">
        <el-card shadow="never" class="dashboard-card notice-card">
          <template #header>
            <span>就诊须知</span>
          </template>
          <ul class="notice-list">
            <li><strong>就诊时间</strong>：上午 08:00–12:00，下午 13:30–17:30；请提前 20 分钟到院取号。</li>
            <li><strong>携带材料</strong>：身份证、医保卡、既往检查报告；复诊请带上既往病历。</li>
            <li><strong>预约取消</strong>：就诊前一天 18:00 前可在「我的预约」取消，逾期需到窗口办理。</li>
            <li><strong>报告领取</strong>：化验类 2 小时、影像类 24 小时出结果，可在「电子病历」查看。</li>
          </ul>
          <div class="notice-tip">
            <el-icon><InfoFilled /></el-icon>
            <span>如需帮助，可在「AI 导诊」描述症状，系统会推荐对应科室。</span>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getMyAppointments } from '../../api/appointment'
import { getPatientRecords } from '../../api/clinical'
import { ArrowRight, InfoFilled } from '@element-plus/icons-vue'
import type { Appointment } from '../../types'

const router = useRouter()
const loading = ref(false)
const recordLoading = ref(false)
const recentRecords = ref<any[]>([])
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
  const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
  const patientId = userInfo.userId || '1'
  try {
    const res = await getMyAppointments(patientId)
    appointments.value = res.data?.content || []
    recordCount.value = appointments.value.filter(a => a.status === 'FINISHED').length
  } catch {} finally {
    loading.value = false
  }
  recordLoading.value = true
  try {
    const res = await getPatientRecords(patientId, 1, 5)
    const data: any = res.data
    recentRecords.value = Array.isArray(data) ? data : (data?.content || [])
  } catch {} finally {
    recordLoading.value = false
  }
})

function formatDate(value?: string) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

function openRecord(row: any) {
  router.push({ path: '/patient/records', query: { recordId: row.recordId } })
}
</script>

<style scoped>
.stat-row { margin-bottom: 24px; }
.quick-actions { height: 100%; }
.action-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.action-item {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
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
  width: 40px;
  height: 40px;
  flex: none;
  border-radius: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 20px;
}
.action-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1;
}
.action-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
  white-space: nowrap;
}
.action-desc {
  font-size: 12px;
  color: var(--text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.action-arrow {
  color: var(--text-muted);
  flex: none;
  transition: transform 0.2s, color 0.2s;
}
.action-item:hover .action-arrow {
  transform: translateX(3px);
  color: var(--primary);
}
.bottom-row { margin-top: 20px; }
.notice-card { height: 100%; }
.notice-list {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--text-secondary);
}
.notice-list strong { color: var(--text-primary); font-weight: 600; }
.notice-tip {
  margin-top: 16px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  background: rgba(0, 150, 199, 0.08);
  color: var(--text-secondary);
  font-size: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.notice-tip .el-icon { color: var(--primary); }
</style>
