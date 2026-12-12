<template>
  <div class="exam-pending">
    <h2 class="page-title">{{ pageTitle }}</h2>

    <el-card shadow="hover" class="dashboard-card">
      <el-table :data="pendingList" stripe v-loading="loading" empty-text="暂无待处理申请">
        <el-table-column prop="patientName" label="患者" width="100" />
        <el-table-column prop="itemName" label="项目名称" width="160" />
        <el-table-column prop="examPosition" label="部位" width="100" />
        <el-table-column prop="examNotes" label="备注" min-width="200" show-overflow-tooltip />
        <el-table-column prop="requestDoctorName" label="申请医生" width="100" />
        <el-table-column prop="orderedAt" label="申请时间" width="160" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="openResultDialog(row)">录入结果</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="resultDialog.visible" title="录入结果" width="500px">
      <el-form :model="resultDialog" label-width="100px">
        <el-form-item label="患者">{{ resultDialog.patientName }}</el-form-item>
        <el-form-item label="项目">{{ resultDialog.itemName }}</el-form-item>
        <el-form-item label="结果" required>
          <el-input v-model="resultDialog.result" type="textarea" :rows="4" placeholder="请输入检查/检验/处置结果" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resultDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitResult">确认提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getPendingExamOrders, submitExamResult } from '../../api/clinical'

const loading = ref(false)
const submitting = ref(false)
const pendingList = ref<any[]>([])

const doctorType = computed(() => {
  try {
    const info = JSON.parse(localStorage.getItem('userInfo') || '{}')
    return info.doctorType || ''
  } catch { return '' }
})

const pageTitle = computed(() => {
  const map: Record<string, string> = { IMAGING: '检查申请处理', LAB: '检验申请处理', TREATMENT: '处置申请处理' }
  return map[doctorType.value] || '医技申请处理'
})

const resultDialog = reactive({
  visible: false,
  examOrderId: '',
  patientName: '',
  itemName: '',
  result: ''
})

async function loadData() {
  if (!doctorType.value) return
  loading.value = true
  try {
    const res = await getPendingExamOrders(doctorType.value)
    pendingList.value = res?.data || []
  } catch { pendingList.value = [] } finally { loading.value = false }
}

function openResultDialog(row: any) {
  resultDialog.examOrderId = row.examOrderId
  resultDialog.patientName = row.patientName
  resultDialog.itemName = row.itemName
  resultDialog.result = ''
  resultDialog.visible = true
}

async function submitResult() {
  if (!resultDialog.result.trim()) { ElMessage.warning('请输入结果'); return }
  submitting.value = true
  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    await submitExamResult({
      examOrderId: resultDialog.examOrderId,
      result: resultDialog.result,
      resultEmployeeId: userInfo.userId || ''
    })
    ElMessage.success('结果已提交')
    resultDialog.visible = false
    loadData()
  } catch (err) { console.error(err) } finally { submitting.value = false }
}

onMounted(loadData)
</script>

<style scoped>
.exam-pending { max-width: 1200px; }
</style>
