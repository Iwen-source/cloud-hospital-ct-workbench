<template>
  <div class="disposal-manage" v-loading="loading">
    <h2 class="page-title">处置管理</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>待处理处置申请</span>
          <el-button type="primary" :icon="Refresh" @click="loadRecords">刷新</el-button>
        </div>
      </template>

      <el-table :data="records" stripe empty-text="暂无处置记录">
        <el-table-column prop="examOrderId" label="申请ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="requestDoctorName" label="开单医生" width="100" />
        <el-table-column prop="itemName" label="处置项目" width="150" />
        <el-table-column prop="examPosition" label="处置部位" width="120">
          <template #default="{ row }">{{ row.examPosition || '-' }}</template>
        </el-table-column>
        <el-table-column prop="price" label="费用" width="100">
          <template #default="{ row }">
            <span class="fee-text">¥{{ row.price?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="orderedAt" label="申请时间" width="180" />
        <el-table-column prop="examNotes" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button 
              type="primary" 
              size="small" 
              @click="startExam(row)" 
              v-if="row.status === 'ORDERED'"
            >开始处置</el-button>
            <el-button 
              type="success" 
              size="small" 
              @click="openResultDialog(row)" 
              v-if="row.status === 'IN_PROGRESS'"
            >录入结果</el-button>
            <el-button 
              type="danger" 
              size="small" 
              @click="cancelExam(row)" 
              v-if="row.status === 'ORDERED' || row.status === 'IN_PROGRESS'"
            >作废</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 录入结果弹窗 -->
    <el-dialog v-model="resultDialogVisible" title="录入处置结果" width="600px">
      <el-form :model="resultForm" label-width="100px">
        <el-form-item label="患者姓名">
          <el-input :value="resultForm.patientName" disabled />
        </el-form-item>
        <el-form-item label="处置项目">
          <el-input :value="resultForm.itemName" disabled />
        </el-form-item>
        <el-form-item label="处置部位">
          <el-input v-model="resultForm.examPosition" placeholder="请输入处置部位" />
        </el-form-item>
        <el-form-item label="处置结果" required>
          <el-input v-model="resultForm.result" type="textarea" :rows="5" placeholder="请输入处置结果" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="resultForm.remark" type="textarea" :rows="2" placeholder="备注信息" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resultDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitResult">提交结果</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getExamOrderList, updateExamOrderStatus, submitExamResult } from '../../api/clinical'
import { useUserStore } from '../../stores/user'

const userStore = useUserStore()
const loading = ref(false)
const submitting = ref(false)
const records = ref<any[]>([])
const resultDialogVisible = ref(false)

const resultForm = reactive({
  examOrderId: '',
  patientName: '',
  itemName: '',
  examPosition: '',
  result: '',
  remark: ''
})

function getStatusType(status: string) {
  const map: Record<string, string> = {
    'ORDERED': 'warning',
    'IN_PROGRESS': 'primary',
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

// 1. 查询待处理列表
async function loadRecords() {
  loading.value = true
  try {
    const res = await getExamOrderList('TREATMENT')
    records.value = res?.data || []
  } catch (error) {
    console.error('加载处置记录失败:', error)
  } finally {
    loading.value = false
  }
}

// 2. 开始处置 (ORDERED → IN_PROGRESS)
async function startExam(row: any) {
  try {
    await ElMessageBox.confirm(`确定开始处置「${row.patientName}」的${row.itemName}？`, '确认')
    await updateExamOrderStatus({
      examOrderId: row.examOrderId,
      status: 'IN_PROGRESS',
      remark: '开始处置'
    })
    ElMessage.success('已开始处置')
    loadRecords()
  } catch (error: any) {
    if (error !== 'cancel') {
      console.error('更新状态失败:', error)
    }
  }
}

// 3. 打开结果录入弹窗
function openResultDialog(row: any) {
  resultForm.examOrderId = row.examOrderId
  resultForm.patientName = row.patientName
  resultForm.itemName = row.itemName
  resultForm.examPosition = row.examPosition || ''
  resultForm.result = ''
  resultForm.remark = ''
  resultDialogVisible.value = true
}

// 4. 提交结果 (IN_PROGRESS → COMPLETED)
async function submitResult() {
  if (!resultForm.result) {
    ElMessage.warning('请输入处置结果')
    return
  }

  submitting.value = true
  try {
    await submitExamResult({
      examOrderId: resultForm.examOrderId,
      result: resultForm.result,
      resultEmployeeId: userStore.userInfo?.userId || '',
      examPosition: resultForm.examPosition,
      remark: resultForm.remark
    })
    ElMessage.success('结果录入成功')
    resultDialogVisible.value = false
    loadRecords()
  } catch (error) {
    console.error('结果录入失败:', error)
  } finally {
    submitting.value = false
  }
}

// 5. 作废申请
async function cancelExam(row: any) {
  try {
    await ElMessageBox.confirm(`确定作废「${row.patientName}」的${row.itemName}？`, '确认', { type: 'warning' })
    await updateExamOrderStatus({
      examOrderId: row.examOrderId,
      status: 'CANCELLED',
      remark: '已作废'
    })
    ElMessage.success('已作废')
    loadRecords()
  } catch (error: any) {
    if (error !== 'cancel') {
      console.error('更新状态失败:', error)
    }
  }
}

onMounted(() => {
  loadRecords()
})
</script>

<style scoped>
.disposal-manage { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.fee-text { color: #f56c6c; font-weight: 600; }
</style>
