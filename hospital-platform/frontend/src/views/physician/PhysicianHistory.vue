<template>
  <div class="physician-history" v-loading="loading">
    <h2 class="page-title">问诊记录</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>当前患者问诊记录</span>
          <el-button type="primary" :icon="Refresh" @click="loadRecord">刷新</el-button>
        </div>
      </template>

      <div v-if="record" class="record-content">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="患者姓名">{{ record.patientName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="医生">{{ record.doctorName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="问诊时间">{{ record.createdAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="getStatusType(record.status)">{{ getStatusText(record.status) }}</el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <el-divider />

        <div class="record-section">
          <h4>主诉</h4>
          <p>{{ record.chiefComplaint || '无' }}</p>
        </div>

        <div class="record-section">
          <h4>现病史</h4>
          <p>{{ record.presentIllness || '无' }}</p>
        </div>

        <div class="record-section">
          <h4>既往史</h4>
          <p>{{ record.pastHistory || '无' }}</p>
        </div>

        <div class="record-section">
          <h4>诊断</h4>
          <p class="diagnosis">{{ record.diagnosis || '无' }}</p>
        </div>
      </div>

      <el-empty v-else description="暂无问诊记录" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getRecordByAppointment } from '../../api/clinical'
import { usePhysicianStore } from '../../stores/physician'

const physicianStore = usePhysicianStore()
const loading = ref(false)
const record = ref<any>(null)

function getStatusType(status: string) {
  const map: Record<string, string> = {
    'DRAFT': 'info',
    'DIAGNOSED': 'warning',
    'COMPLETED': 'success'
  }
  return map[status] || 'info'
}

function getStatusText(status: string) {
  const map: Record<string, string> = {
    'DRAFT': '草稿',
    'DIAGNOSED': '已诊断',
    'COMPLETED': '已完成'
  }
  return map[status] || status || '-'
}

async function loadRecord() {
  if (!physicianStore.appointmentId) {
    record.value = null
    return
  }
  
  loading.value = true
  try {
    const res = await getRecordByAppointment(physicianStore.appointmentId)
    record.value = res?.data || null
  } catch (error) {
    console.error('加载问诊记录失败:', error)
    record.value = null
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadRecord()
})
</script>

<style scoped>
.physician-history { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.record-content { margin-top: 16px; }
.record-section { margin-bottom: 20px; }
.record-section h4 { 
  margin: 0 0 8px; 
  color: #303133; 
  font-size: 14px;
  font-weight: 600;
}
.record-section p { 
  margin: 0; 
  color: #606266; 
  line-height: 1.8;
  padding: 12px;
  background: #f5f7fa;
  border-radius: 4px;
}
.diagnosis {
  color: #f56c6c !important;
  font-weight: 600;
}
</style>
