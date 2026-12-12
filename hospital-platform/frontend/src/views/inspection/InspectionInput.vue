<template>
  <div class="inspection-input" v-loading="loading">
    <h2 class="page-title">检验录入</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>待录入结果列表</span>
          <el-button type="primary" :icon="Refresh" @click="loadList">刷新</el-button>
        </div>
      </template>

      <el-table :data="inspectionList" stripe empty-text="暂无待录入结果">
        <el-table-column prop="examOrderId" label="检验ID" width="100" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="requestDoctorName" label="开单医生" width="100" />
        <el-table-column prop="itemName" label="检验项目" width="150" />
        <el-table-column prop="examPosition" label="检验部位" width="120">
          <template #default="{ row }">{{ row.examPosition || row.bodyPart || '-' }}</template>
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
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button 
              type="primary" 
              size="small" 
              @click="startExam(row)" 
              v-if="row.status === 'ORDERED'"
            >开始检验</el-button>
            <el-button 
              type="success" 
              size="small" 
              @click="openInputDialog(row)" 
              v-if="row.status === 'IN_PROGRESS'"
            >录入结果</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 结果录入弹窗 -->
    <el-dialog v-model="inputDialogVisible" title="录入检验结果" width="600px">
      <el-form :model="inputForm" label-width="100px">
        <el-form-item label="患者姓名">
          <el-input :value="inputForm.patientName" disabled />
        </el-form-item>
        <el-form-item label="检验项目">
          <el-input :value="inputForm.itemName" disabled />
        </el-form-item>
        <el-form-item label="检验部位">
          <el-input v-model="inputForm.examPosition" placeholder="请输入检验部位" />
        </el-form-item>
        <el-form-item label="检验结果" required>
          <el-input v-model="inputForm.result" type="textarea" :rows="5" placeholder="请输入检验结果" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="inputForm.remark" type="textarea" :rows="2" placeholder="备注信息" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="inputDialogVisible = false">取消</el-button>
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
const inspectionList = ref<any[]>([])
const inputDialogVisible = ref(false)

const inputForm = reactive({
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

// 查询待处理列表（显示 ORDERED 和 IN_PROGRESS 状态）
async function loadList() {
  loading.value = true
  try {
    // 获取所有申请，前端筛选可操作的状态
    const res = await getExamOrderList('LAB')
    inspectionList.value = (res?.data || []).filter((item: any) => 
      item.status === 'ORDERED' || item.status === 'IN_PROGRESS'
    )
  } catch (error) {
    console.error('加载列表失败:', error)
  } finally {
    loading.value = false
  }
}

// 开始检验 (ORDERED → IN_PROGRESS)
async function startExam(row: any) {
  try {
    await ElMessageBox.confirm(`确定开始检验「${row.patientName}」的${row.itemName}？`, '确认')
    await updateExamOrderStatus({
      examOrderId: row.examOrderId,
      status: 'IN_PROGRESS',
      remark: '开始检验'
    })
    ElMessage.success('已开始检验')
    loadList()
  } catch (error: any) {
    if (error !== 'cancel') {
      console.error('更新状态失败:', error)
    }
  }
}

// 打开结果录入弹窗
function openInputDialog(row: any) {
  inputForm.examOrderId = row.examOrderId
  inputForm.patientName = row.patientName
  inputForm.itemName = row.itemName
  inputForm.examPosition = row.examPosition || ''
  inputForm.result = ''
  inputForm.remark = ''
  inputDialogVisible.value = true
}

// 提交结果 (IN_PROGRESS → COMPLETED)
async function submitResult() {
  if (!inputForm.result) {
    ElMessage.warning('请输入检验结果')
    return
  }

  submitting.value = true
  try {
    await submitExamResult({
      examOrderId: inputForm.examOrderId,
      result: inputForm.result,
      resultEmployeeId: userStore.userInfo?.userId || '',
      examPosition: inputForm.examPosition,
      remark: inputForm.remark
    })
    ElMessage.success('结果录入成功')
    inputDialogVisible.value = false
    loadList()
  } catch (error) {
    console.error('结果录入失败:', error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadList()
})
</script>

<style scoped>
.inspection-input { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.fee-text { color: #f56c6c; font-weight: 600; }
</style>
