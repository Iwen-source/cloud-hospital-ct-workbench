<template>
  <div class="check-apply" v-loading="loading">
    <h2 class="page-title">检查申请</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>待检查申请列表</span>
          <el-button type="primary" :icon="Refresh" @click="loadApplyList">刷新</el-button>
        </div>
      </template>

      <el-table :data="applyList" stripe empty-text="暂无待检查申请">
        <el-table-column prop="examOrderId" label="申请ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="itemName" label="检查项目" width="150" />
        <el-table-column prop="bodyPart" label="检查部位" width="120" />
        <el-table-column prop="examNotes" label="备注" />
        <el-table-column prop="orderedAt" label="申请时间" width="180" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="startCheck(row)" :disabled="row.status !== 'PENDING'">开始检查</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getPendingExamOrders, submitExamResult } from '../../api/clinical'
import { useUserStore } from '../../stores/user'

const userStore = useUserStore()
const loading = ref(false)
const applyList = ref<any[]>([])

function getStatusType(status: string) {
  const map: Record<string, string> = {
    'PENDING': 'warning',
    'IN_PROGRESS': 'primary',
    'COMPLETED': 'success'
  }
  return map[status] || 'info'
}

function getStatusText(status: string) {
  const map: Record<string, string> = {
    'PENDING': '待检查',
    'IN_PROGRESS': '进行中',
    'COMPLETED': '已完成'
  }
  return map[status] || status
}

async function loadApplyList() {
  loading.value = true
  try {
    const res = await getPendingExamOrders('IMAGING')
    applyList.value = res?.data || []
  } catch (error) {
    console.error('加载检查申请列表失败:', error)
  } finally {
    loading.value = false
  }
}

async function startCheck(row: any) {
  try {
    await submitExamResult({
      examOrderId: row.examOrderId,
      status: 'IN_PROGRESS'
    })
    ElMessage.success('已开始检查')
    loadApplyList()
  } catch (error) {
    console.error('开始检查失败:', error)
  }
}

onMounted(() => {
  loadApplyList()
})
</script>

<style scoped>
.check-apply { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>