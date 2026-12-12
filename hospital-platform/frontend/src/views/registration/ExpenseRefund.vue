<template>
  <div class="expense-refund" v-loading="loading">
    <h2 class="page-title">退费</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>已收费记录</span>
          <div>
            <el-input v-model="searchKeyword" placeholder="搜索患者姓名" style="width: 200px; margin-right: 10px" clearable @clear="loadRecords" />
            <el-button type="primary" :icon="Refresh" @click="loadRecords">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="filteredRecords" stripe empty-text="暂无已收费记录">
        <el-table-column prop="settlementId" label="结算ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="settlementTypeName" label="费用类型" width="120" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">
            <span>¥{{ row.amount?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="settlementMethodName" label="支付方式" width="120" />
        <el-table-column prop="settlementTime" label="结算时间" width="180" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PAID' ? 'success' : 'danger'">
              {{ row.status === 'PAID' ? '已收费' : '已退费' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button 
              v-if="row.status === 'PAID'" 
              type="danger" 
              size="small" 
              @click="openRefundDialog(row)"
            >
              退费
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 退费弹窗 -->
    <el-dialog v-model="refundDialogVisible" title="退费" width="500px">
      <el-form :model="refundForm" label-width="100px">
        <el-form-item label="患者姓名">
          <el-input :value="refundForm.patientName" disabled />
        </el-form-item>
        <el-form-item label="费用类型">
          <el-input :value="refundForm.settlementTypeName" disabled />
        </el-form-item>
        <el-form-item label="退费金额">
          <el-input :value="`¥${refundForm.amount?.toFixed(2)}`" disabled />
        </el-form-item>
        <el-form-item label="退费原因" required>
          <el-input v-model="refundForm.refundReason" type="textarea" placeholder="请输入退费原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="refundDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="refundLoading" @click="handleRefund">确认退费</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { refundSettlement, querySettlementRecords } from '../../api/appointment'
import { getRequestErrorMessage } from '../../api/request'
import { useUserStore } from '../../stores/user'
import type { SettlementVO } from '../../types'

const userStore = useUserStore()
const loading = ref(false)
const refundLoading = ref(false)
const searchKeyword = ref('')
const records = ref<SettlementVO[]>([])
const refundDialogVisible = ref(false)

const refundForm = reactive({
  settlementId: '',
  patientName: '',
  settlementTypeName: '',
  amount: 0,
  refundReason: ''
})

const filteredRecords = computed(() => {
  if (!searchKeyword.value) return records.value
  const keyword = searchKeyword.value.toLowerCase()
  return records.value.filter(r => 
    r.patientName?.toString().toLowerCase().includes(keyword)
  )
})

async function loadRecords() {
  loading.value = true
  try {
    const res = await querySettlementRecords({
      patientName: searchKeyword.value || undefined,
      page: 1,
      size: 100
    })
    records.value = (res?.data?.content || []).filter(isRefundableRecord)
  } catch (error) {
    records.value = []
    console.error('加载结算记录失败:', error)
    ElMessage.error(getRequestErrorMessage(error) || '加载结算记录失败')
  } finally {
    loading.value = false
  }
}

function isRefundableRecord(record: SettlementVO) {
  return record.status === 'PAID' && Number(record.amount || 0) > 0 && Boolean(record.settlementId)
}

function openRefundDialog(record: SettlementVO) {
  refundForm.settlementId = record.settlementId
  refundForm.patientName = record.patientName?.toString() || ''
  refundForm.settlementTypeName = record.settlementTypeName
  refundForm.amount = record.amount
  refundForm.refundReason = ''
  refundDialogVisible.value = true
}

async function handleRefund() {
  if (!refundForm.refundReason) {
    ElMessage.warning('请输入退费原因')
    return
  }

  await ElMessageBox.confirm('确认退费？', '提示', { type: 'warning' })
  
  refundLoading.value = true
  try {
    await refundSettlement({
      settlementId: refundForm.settlementId,
      refundReason: refundForm.refundReason,
      operatorId: userStore.userInfo?.userId
    })
    ElMessage.success('退费成功')
    refundDialogVisible.value = false
    loadRecords()
  } catch (error) {
    console.error('退费失败:', error)
  } finally {
    refundLoading.value = false
  }
}

onMounted(() => {
  loadRecords()
})
</script>

<style scoped>
.expense-refund { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>
