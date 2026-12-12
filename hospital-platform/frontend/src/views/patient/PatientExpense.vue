<template>
  <div class="patient-expense" v-loading="loading">
    <h2 class="page-title">费用查询</h2>

    <!-- 费用统计 -->
    <el-row :gutter="20" class="stat-row">
      <el-col :xs="12" :sm="6">
        <div class="stat-card blue">
          <div class="stat-value">¥{{ totalExpense.toFixed(2) }}</div>
          <div class="stat-label">总费用</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card green">
          <div class="stat-value">¥{{ paidExpense.toFixed(2) }}</div>
          <div class="stat-label">已支付</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card orange">
          <div class="stat-value">¥{{ unpaidExpense.toFixed(2) }}</div>
          <div class="stat-label">待支付</div>
        </div>
      </el-col>
    </el-row>

    <!-- 费用明细 -->
    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>费用明细</span>
          <el-button type="primary" :icon="Refresh" @click="loadExpenses">刷新</el-button>
        </div>
      </template>

      <el-table :data="expenseList" stripe empty-text="暂无费用记录">
        <el-table-column prop="settlementTypeName" label="费用类型" width="120">
          <template #default="{ row }">
            <el-tag :type="getTypeTag(row.settlementType)">{{ row.settlementTypeName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="120">
          <template #default="{ row }">
            <span class="fee-text">¥{{ row.amount?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="settlementMethodName" label="支付方式" width="120" />
        <el-table-column prop="settlementTime" label="支付时间" width="180" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PAID' ? 'success' : 'danger'">
              {{ row.status === 'PAID' ? '已支付' : '已退费' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="refundReason" label="退费原因" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getPatientSettlementHistory } from '../../api/appointment'
import { useUserStore } from '../../stores/user'
import type { SettlementVO } from '../../types'

const userStore = useUserStore()
const loading = ref(false)
const expenseList = ref<SettlementVO[]>([])

const totalExpense = computed(() => {
  return expenseList.value
    .filter(item => item.status === 'PAID')
    .reduce((sum, item) => sum + (item.amount || 0), 0)
})

const paidExpense = computed(() => {
  return expenseList.value
    .filter(item => item.status === 'PAID')
    .reduce((sum, item) => sum + (item.amount || 0), 0)
})

const unpaidExpense = computed(() => {
  return expenseList.value
    .filter(item => item.status === 'REFUNDED')
    .reduce((sum, item) => sum + Math.abs(item.amount || 0), 0)
})

function getTypeTag(type: string) {
  const map: Record<string, string> = {
    'REGISTRATION': '',
    'EXAMINATION': 'warning',
    'DRUG': 'success'
  }
  return map[type] || 'info'
}

async function loadExpenses() {
  const patientId = userStore.userInfo?.userId
  if (!patientId) return
  
  loading.value = true
  try {
    const res = await getPatientSettlementHistory(String(patientId))
    expenseList.value = res?.data || []
  } catch (error) {
    console.error('加载费用记录失败:', error)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadExpenses()
})
</script>

<style scoped>
.patient-expense { max-width: 1200px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.stat-row { margin-bottom: 24px; }
.stat-card {
  padding: 20px;
  border-radius: 12px;
  color: #fff;
  text-align: center;
}
.stat-card.blue { background: linear-gradient(135deg, #409eff, #337ecc); }
.stat-card.green { background: linear-gradient(135deg, #67c23a, #529b2e); }
.stat-card.orange { background: linear-gradient(135deg, #e6a23c, #b88230); }
.stat-value { font-size: 24px; font-weight: 700; }
.stat-label { font-size: 14px; margin-top: 8px; opacity: 0.9; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.fee-text { color: #f56c6c; font-weight: 600; }
</style>
