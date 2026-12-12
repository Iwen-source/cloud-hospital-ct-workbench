<template>
  <div class="expense-query">
    <h2 class="page-title">费用查询</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>患者费用记录</span>
          <div class="query-actions">
            <el-input
              v-model.trim="query.patientName"
              placeholder="患者姓名 / 部分姓名"
              clearable
              @clear="handleSearch"
              @keyup.enter="handleSearch"
            />
            <el-input
              v-model.trim="query.patientId"
              placeholder="患者ID"
              clearable
              @clear="handleSearch"
              @keyup.enter="handleSearch"
            />
            <el-button type="primary" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="loadRecords">刷新</el-button>
          </div>
        </div>
      </template>

      <el-alert
        v-if="errorMessage"
        class="query-error"
        type="error"
        :title="errorMessage"
        :closable="false"
        show-icon
      />

      <el-table
        v-loading="loading"
        :data="records"
        stripe
        :empty-text="emptyText"
      >
        <el-table-column prop="settlementId" label="结算ID" width="150">
          <template #default="{ row }">{{ row.settlementId || '-' }}</template>
        </el-table-column>
        <el-table-column prop="patientName" label="患者姓名" width="110">
          <template #default="{ row }">{{ row.patientName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="patientId" label="患者ID" width="130" />
        <el-table-column prop="settlementTypeName" label="费用类型" width="120" />
        <el-table-column prop="feeItemName" label="费用项目" min-width="150">
          <template #default="{ row }">{{ row.feeItemName || row.settlementTypeName || '-' }}</template>
        </el-table-column>
        <el-table-column label="金额" width="120">
          <template #default="{ row }">
            <span :class="{ 'refund-amount': Number(row.amount) < 0 }">{{ formatMoney(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="支付方式" width="120">
          <template #default="{ row }">{{ row.settlementMethodName || (row.status === 'UNPAID' ? '未支付' : '-') }}</template>
        </el-table-column>
        <el-table-column label="结算时间" width="180">
          <template #default="{ row }">{{ row.settlementTime || '-' }}</template>
        </el-table-column>
        <el-table-column label="关联挂号ID" width="150">
          <template #default="{ row }">{{ row.appointmentId || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">
              {{ statusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-row">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :page-sizes="[10, 20, 30, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="loadRecords"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { querySettlementRecords } from '../../api/appointment'
import { getRequestErrorMessage } from '../../api/request'
import type { SettlementStatus, SettlementVO } from '../../types'

const loading = ref(false)
const errorMessage = ref('')
const records = ref<SettlementVO[]>([])
const total = ref(0)
let requestSeq = 0

const query = reactive({
  patientName: '',
  patientId: '',
  page: 1,
  size: 20
})

const hasSearchCondition = computed(() => Boolean(query.patientName || query.patientId))
const emptyText = computed(() => {
  if (errorMessage.value) return '费用记录加载失败，请稍后重试'
  return hasSearchCondition.value ? '未查询到该患者的费用记录' : '暂无费用记录'
})

function formatMoney(value: unknown) {
  const amount = Number(value || 0)
  return `¥${amount.toFixed(2)}`
}

function statusText(status?: SettlementStatus | string) {
  if (status === 'PAID') return '已支付'
  if (status === 'REFUNDED') return '已退款'
  if (status === 'UNPAID') return '待支付'
  if (status === 'CANCELLED') return '已取消'
  return status || '未知'
}

function statusType(status?: SettlementStatus | string) {
  if (status === 'PAID') return 'success'
  if (status === 'REFUNDED') return 'danger'
  if (status === 'UNPAID') return 'warning'
  if (status === 'CANCELLED') return 'info'
  return 'info'
}

function handleSearch() {
  query.page = 1
  records.value = []
  total.value = 0
  loadRecords()
}

function handleSizeChange() {
  query.page = 1
  loadRecords()
}

async function loadRecords() {
  const seq = ++requestSeq
  loading.value = true
  errorMessage.value = ''
  try {
    const res = await querySettlementRecords({
      patientName: query.patientName || undefined,
      patientId: query.patientId || undefined,
      page: query.page,
      size: query.size
    })
    if (seq !== requestSeq) return
    const pageData = res?.data
    records.value = pageData?.content || []
    total.value = Number(pageData?.total || 0)
  } catch (error) {
    if (seq !== requestSeq) return
    records.value = []
    total.value = 0
    errorMessage.value = getRequestErrorMessage(error) || '费用记录加载失败，请稍后重试'
    ElMessage.error('费用记录加载失败，请稍后重试')
    console.error('加载费用记录失败:', error)
  } finally {
    if (seq === requestSeq) {
      loading.value = false
    }
  }
}

onMounted(() => {
  loadRecords()
})
</script>

<style scoped>
.expense-query { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; gap: 16px; }
.query-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; justify-content: flex-end; }
.query-actions .el-input { width: 190px; }
.query-error { margin-bottom: 12px; }
.refund-amount { color: #f56c6c; }
.pagination-row { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
