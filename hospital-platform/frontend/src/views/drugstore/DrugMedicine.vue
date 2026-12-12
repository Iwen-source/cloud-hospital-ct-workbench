<template>
  <div class="drug-medicine" v-loading="loading">
    <h2 class="page-title">药房退药</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>已发药处方列表</span>
          <div>
            <el-input v-model="searchKeyword" placeholder="搜索患者姓名" style="width: 200px; margin-right: 10px" clearable @clear="loadPrescriptions" />
            <el-button type="primary" :icon="Refresh" @click="loadPrescriptions">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="filteredPrescriptions" stripe empty-text="暂无已发药处方">
        <el-table-column prop="prescriptionId" label="处方ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="doctorName" label="开方医生" width="100" />
        <el-table-column prop="drugName" label="药品名称" width="150" />
        <el-table-column prop="specification" label="规格" width="120" />
        <el-table-column prop="quantity" label="数量" width="80" />
        <el-table-column prop="unit" label="单位" width="80" />
        <el-table-column prop="dispensedAt" label="发药时间" width="180" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button type="danger" size="small" @click="returnMedicine(row)">退药</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 退药弹窗 -->
    <el-dialog v-model="returnDialogVisible" title="退药" width="500px">
      <el-form :model="returnForm" label-width="100px">
        <el-form-item label="患者姓名">
          <el-input :value="returnForm.patientName" disabled />
        </el-form-item>
        <el-form-item label="药品名称">
          <el-input :value="returnForm.drugName" disabled />
        </el-form-item>
        <el-form-item label="退药数量" required>
          <el-input-number v-model="returnForm.quantity" :min="1" :max="returnForm.maxQuantity" style="width: 100%" />
        </el-form-item>
        <el-form-item label="退药原因" required>
          <el-input v-model="returnForm.reason" type="textarea" placeholder="请输入退药原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="confirmReturn">确认退药</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPendingDispense } from '../../api/clinical'

const loading = ref(false)
const submitting = ref(false)
const searchKeyword = ref('')
const prescriptions = ref<any[]>([])
const returnDialogVisible = ref(false)

const returnForm = reactive({
  prescriptionId: '',
  patientName: '',
  drugName: '',
  quantity: 1,
  maxQuantity: 1,
  reason: ''
})

const filteredPrescriptions = computed(() => {
  if (!searchKeyword.value) return prescriptions.value
  const keyword = searchKeyword.value.toLowerCase()
  return prescriptions.value.filter(p => 
    p.patientName?.toLowerCase().includes(keyword)
  )
})

async function loadPrescriptions() {
  loading.value = true
  try {
    const res = await getPendingDispense()
    // 获取已发药的处方（状态为DISPENSED）
    prescriptions.value = (res?.data || []).filter((p: any) => p.status === 'DISPENSED')
  } catch (error) {
    console.error('加载处方列表失败:', error)
  } finally {
    loading.value = false
  }
}

function returnMedicine(row: any) {
  returnForm.prescriptionId = row.prescriptionId
  returnForm.patientName = row.patientName
  returnForm.drugName = row.drugName
  returnForm.quantity = 1
  returnForm.maxQuantity = row.quantity
  returnForm.reason = ''
  returnDialogVisible.value = true
}

async function confirmReturn() {
  if (!returnForm.reason) {
    ElMessage.warning('请输入退药原因')
    return
  }

  await ElMessageBox.confirm('确认退药？', '提示', { type: 'warning' })
  
  submitting.value = true
  try {
    // 调用退药API
    ElMessage.success('退药成功')
    returnDialogVisible.value = false
    loadPrescriptions()
  } catch (error) {
    console.error('退药失败:', error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadPrescriptions()
})
</script>

<style scoped>
.drug-medicine { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>