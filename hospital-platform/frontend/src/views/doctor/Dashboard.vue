<template>
  <div class="doctor-dashboard">
    <h2 class="page-title">医生工作台</h2>

    <el-row :gutter="20" class="stat-row">
      <el-col :xs="12" :sm="6">
        <div class="stat-card orange">
          <div class="stat-value">{{ waitingCount }}</div>
          <div class="stat-label">待诊患者</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card blue">
          <div class="stat-value">{{ consultingCount }}</div>
          <div class="stat-label">就诊中</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card green">
          <div class="stat-value">{{ completedCount }}</div>
          <div class="stat-label">已完成</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card purple">
          <div class="stat-value">{{ todayTotal }}</div>
          <div class="stat-label">今日总数</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :span="24" :lg="10">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <span>快捷操作</span>
          </template>
          <div class="action-grid">
            <div class="action-item" @click="$router.push('/doctor/waiting')">
              <div class="action-icon" style="background: linear-gradient(135deg, #0077b6, #023e8a);"><el-icon><User /></el-icon></div>
              <span>待诊列表</span>
            </div>
            <div class="action-item" @click="$router.push('/doctor/consultation')">
              <div class="action-icon" style="background: linear-gradient(135deg, #00b4d8, #0077b6);"><el-icon><Document /></el-icon></div>
              <span>开始问诊</span>
            </div>
            <div class="action-item" @click="$router.push('/doctor/ai')">
              <div class="action-icon" style="background: linear-gradient(135deg, #48cae4, #0096c7);"><el-icon><MagicStick /></el-icon></div>
              <span>AI辅助诊断</span>
            </div>
            <div class="action-item" @click="handleWalkIn">
              <div class="action-icon" style="background: linear-gradient(135deg, #0096c7, #0077b6);"><el-icon><Plus /></el-icon></div>
              <span>线下加号</span>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="24" :lg="14">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <span>待诊患者</span>
            <el-button text type="primary" size="small" @click="$router.push('/doctor/waiting')">查看全部 →</el-button>
          </template>
          <el-table :data="recentPatients" stripe v-loading="loading" empty-text="暂无待诊患者">
            <el-table-column prop="patientName" label="姓名" width="80" />
            <el-table-column prop="visitNumber" label="序号" width="70" />
            <el-table-column prop="sourceType" label="来源" width="80">
              <template #default="{ row }">
                <el-tag :type="row.sourceType === 'ONLINE' ? 'success' : 'warning'" size="small" effect="plain">
                  {{ row.sourceType === 'ONLINE' ? '线上' : '线下' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="80">
              <template #default="{ row }">
                <el-tag :type="row.status === 'WAITING' ? 'warning' : row.status === 'DOCTORING' ? 'primary' : 'success'" size="small" effect="plain">
                  {{ row.status === 'WAITING' ? '待诊' : row.status === 'DOCTORING' ? '叫号中' : '已完成' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button type="primary" size="small" @click="startConsult(row)">接诊</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="walkInDialog.visible" title="线下加号" width="500px">
      <el-form :model="walkInDialog.form" label-width="100px">
        <el-form-item label="患者ID" required>
          <el-input v-model="walkInDialog.form.patientId" style="width: 100%" />
        </el-form-item>
        <el-form-item label="身份证号" required>
          <el-input v-model="walkInDialog.form.idCard" placeholder="请输入身份证号" />
        </el-form-item>
        <el-form-item label="排班ID" required>
          <el-input v-model="walkInDialog.form.scheduleId" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="walkInDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="walkInLoading" @click="confirmWalkIn">确认加号</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getWaitingList, walkInAppointment } from '../../api/appointment'
import type { WaitingPatient } from '../../types'

const router = useRouter()
const loading = ref(false)
const walkInLoading = ref(false)
const waitingList = ref<WaitingPatient[]>([])

const waitingCount = computed(() => waitingList.value.filter(p => p.status === 'WAITING').length)
const consultingCount = computed(() => waitingList.value.filter(p => p.status === 'DOCTORING').length)
const completedCount = computed(() => waitingList.value.filter(p => p.status === 'FINISHED').length)
const todayTotal = computed(() => waitingList.value.length)
const recentPatients = computed(() => waitingList.value.slice(0, 5))

const walkInDialog = reactive({
  visible: false,
  form: { patientId: '', idCard: '', scheduleId: '' }
})

async function loadData() {
  loading.value = true
  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    const res = await getWaitingList(userInfo.doctorId || 1)
    waitingList.value = res.data || []
  } catch {} finally { loading.value = false }
}

function startConsult(row: WaitingPatient) {
  router.push(`/doctor/consultation/${row.appointmentId}`)
}

function handleWalkIn() {
  walkInDialog.visible = true
  walkInDialog.form = { patientId: '', idCard: '', scheduleId: '' }
}

async function confirmWalkIn() {
  walkInLoading.value = true
  try {
    await walkInAppointment({
      scheduleId: walkInDialog.form.scheduleId,
      patientId: walkInDialog.form.patientId || undefined,
      idCardNo: walkInDialog.form.idCard || undefined,
    })
    ElMessage.success('加号成功')
    walkInDialog.visible = false
    loadData()
  } catch {} finally { walkInLoading.value = false }
}

onMounted(loadData)
</script>

<style scoped>
.stat-row { margin-bottom: 24px; }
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
  width: 44px; height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 22px;
}
.action-item span { font-size: 13px; font-weight: 500; color: var(--text-primary); }
</style>
