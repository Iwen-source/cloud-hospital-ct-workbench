<template>
  <div class="expense-manage" v-loading="loading">
    <h2 class="page-title">费用记录查看</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>费用记录</span>
          <div>
            <el-date-picker
              v-model="dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              value-format="YYYY-MM-DD"
              style="width: 240px; margin-right: 10px"
              @change="loadRecords"
            />
            <el-select v-model="filterType" placeholder="费用类型" style="width: 120px; margin-right: 10px" clearable @change="loadRecords">
              <el-option label="挂号费" value="REGISTRATION" />
              <el-option label="检查费" value="EXAMINATION" />
              <el-option label="药品费" value="DRUG" />
            </el-select>
            <el-button type="primary" :icon="Refresh" @click="loadRecords">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="filteredRecords" stripe empty-text="暂无费用记录">
        <el-table-column prop="settlementId" label="结算ID" width="120" />
        <el-table-column prop="appointmentId" label="挂号ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="settlementTypeName" label="费用类型" width="120" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">
            <span :class="{ 'refund-amount': row.amount < 0 }">¥{{ row.amount?.toFixed(2) }}</span>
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
        <el-table-column prop="operatorName" label="操作员" width="100" />
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 统计信息 -->
    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :span="12">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-item">
            <span class="stat-label">总收入</span>
            <span class="stat-value income">¥{{ totalIncome.toFixed(2) }}</span>
          </div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-item">
            <span class="stat-label">总退费</span>
            <span class="stat-value refund">¥{{ totalRefund.toFixed(2) }}</span>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { querySettlementRecords } from '../../api/appointment'
import { getRequestErrorMessage } from '../../api/request'
import type { SettlementVO } from '../../types'

const loading = ref(false)
const records = ref<SettlementVO[]>([])
const dateRange = ref<string[]>([])
const filterType = ref('')
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)

const filteredRecords = computed(() => {
  let result = records.value
  
  if (filterType.value) {
    result = result.filter(r => r.settlementType === filterType.value)
  }

  if (dateRange.value?.length === 2) {
    const [startDate, endDate] = dateRange.value
    result = result.filter(r => {
      const recordDate = getRecordDate(r)
      return Boolean(recordDate && recordDate >= startDate && recordDate <= endDate)
    })
  }
  
  return result
})

const totalIncome = computed(() => {
  return records.value
    .filter(r => r.status === 'PAID' && r.amount > 0)
    .reduce((sum, r) => sum + r.amount, 0)
})

const totalRefund = computed(() => {
  return Math.abs(records.value
    .filter(r => r.status === 'REFUNDED' && r.amount < 0)
    .reduce((sum, r) => sum + r.amount, 0))
})

async function loadRecords() {
  loading.value = true
  try {
    const res = await querySettlementRecords({
      page: currentPage.value,
      size: pageSize.value
    })
    const pageData = res?.data
    records.value = pageData?.content || []
    total.value = Number(pageData?.total || 0)
  } catch (error) {
    records.value = []
    total.value = 0
    console.error('加载费用记录失败:', error)
    ElMessage.error(getRequestErrorMessage(error) || '加载费用记录失败')
  } finally {
    loading.value = false
  }
}

function getRecordDate(record: SettlementVO) {
  const value = record.settlementTime || record.createdAt
  return value ? String(value).slice(0, 10) : ''
}

function handleSizeChange(size: number) {
  pageSize.value = size
  loadRecords()
}

function handleCurrentChange(page: number) {
  currentPage.value = page
  loadRecords()
}

onMounted(() => {
  loadRecords()
})
</script>

<style scoped>
.expense-manage { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.pagination-wrapper { margin-top: 20px; display: flex; justify-content: flex-end; }
.refund-amount { color: #f56c6c; }
.stat-card { text-align: center; }
.stat-item { display: flex; flex-direction: column; gap: 10px; }
.stat-label { font-size: 14px; color: #909399; }
.stat-value { font-size: 24px; font-weight: 600; }
.stat-value.income { color: #67c23a; }
.stat-value.refund { color: #f56c6c; }
</style>
