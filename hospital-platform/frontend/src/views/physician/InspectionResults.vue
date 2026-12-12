<template>
  <div class="inspection-results" v-loading="loading">
    <h2 class="page-title">检验结果</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>检验结果列表</span>
          <el-button type="primary" :icon="Refresh" @click="loadResults">刷新</el-button>
        </div>
      </template>

      <el-table :data="results" stripe empty-text="暂无检验结果">
        <el-table-column prop="examOrderId" label="检验ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="requestDoctorName" label="开单医生" width="100" />
        <el-table-column prop="itemName" label="检验项目" width="150" />
        <el-table-column prop="examPosition" label="检验部位" width="120">
          <template #default="{ row }">{{ row.examPosition || row.bodyPart || '-' }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="检验结果" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.status === 'COMPLETED' ? (row.resultSummary || '-') : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="resultTime" label="完成时间" width="180" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button 
              type="primary" 
              size="small" 
              @click="viewResult(row)"
              :disabled="row.status !== 'COMPLETED'"
            >查看详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 结果详情弹窗 -->
    <el-dialog v-model="resultDialogVisible" title="检验结果详情" width="600px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="检验项目">{{ currentResult.itemName }}</el-descriptions-item>
        <el-descriptions-item label="检验部位">{{ currentResult.examPosition || currentResult.bodyPart || '-' }}</el-descriptions-item>
        <el-descriptions-item label="患者姓名">{{ currentResult.patientName }}</el-descriptions-item>
        <el-descriptions-item label="开单医生">{{ currentResult.requestDoctorName }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="getStatusType(currentResult.status)">{{ getStatusText(currentResult.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="费用">¥{{ currentResult.price?.toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ currentResult.orderedAt }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ currentResult.resultTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="检验结果" :span="2">{{ currentResult.resultSummary || '暂无结果' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ currentResult.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getExamOrdersByRecordId } from '../../api/clinical'
import { usePhysicianStore } from '../../stores/physician'

const physicianStore = usePhysicianStore()
const loading = ref(false)
const results = ref<any[]>([])
const resultDialogVisible = ref(false)
const currentResult = ref<any>({})

function getStatusType(status: string) {
  const map: Record<string, string> = {
    'ORDERED': 'info',
    'IN_PROGRESS': 'warning',
    'COMPLETED': 'success',
    'CANCELLED': 'info'
  }
  return map[status] || 'info'
}

function getStatusText(status: string) {
  const map: Record<string, string> = {
    'ORDERED': '已开立',
    'IN_PROGRESS': '执行中',
    'COMPLETED': '已完成',
    'CANCELLED': '已作废'
  }
  return map[status] || status
}

async function loadResults() {
  if (!physicianStore.recordId) {
    results.value = []
    return
  }
  
  loading.value = true
  try {
    const res = await getExamOrdersByRecordId(physicianStore.recordId)
    const data = Array.isArray(res?.data) ? res.data : res?.data?.content || []
    // 只显示检验类型（LAB）
    results.value = data.filter((item: any) => !item.examType || item.examType === 'LAB')
  } catch (error) {
    console.error('加载检验结果失败:', error)
  } finally {
    loading.value = false
  }
}

function viewResult(row: any) {
  currentResult.value = row
  resultDialogVisible.value = true
}

onMounted(() => {
  loadResults()
})
</script>

<style scoped>
.inspection-results { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>
