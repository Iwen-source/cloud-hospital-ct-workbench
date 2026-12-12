<template>
  <div class="tran-history" v-loading="loading">
    <h2 class="page-title">交易记录</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>药品交易记录</span>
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
            <el-select v-model="filterType" placeholder="交易类型" style="width: 120px; margin-right: 10px" clearable @change="loadRecords">
              <el-option label="发药" value="DISPENSE" />
              <el-option label="退药" value="RETURN" />
              <el-option label="入库" value="STOCK_IN" />
              <el-option label="出库" value="STOCK_OUT" />
            </el-select>
            <el-button type="primary" :icon="Refresh" @click="loadRecords">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="filteredRecords" stripe empty-text="暂无交易记录">
        <el-table-column prop="transactionId" label="交易ID" width="120" />
        <el-table-column prop="drugName" label="药品名称" width="150" />
        <el-table-column prop="type" label="交易类型" width="100">
          <template #default="{ row }">
            <el-tag :type="getTypeTag(row.type)">{{ getTypeText(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="100">
          <template #default="{ row }">
            <span :class="{ 'return-quantity': row.type === 'RETURN' || row.type === 'STOCK_OUT' }">
              {{ row.type === 'RETURN' || row.type === 'STOCK_OUT' ? '-' : '+' }}{{ row.quantity }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="operatorName" label="操作员" width="100" />
        <el-table-column prop="transactionTime" label="交易时间" width="180" />
        <el-table-column prop="remark" label="备注" />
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
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'

const loading = ref(false)
const records = ref<any[]>([])
const dateRange = ref<string[]>([])
const filterType = ref('')
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)

const filteredRecords = computed(() => {
  if (!filterType.value) return records.value
  return records.value.filter(r => r.type === filterType.value)
})

function getTypeTag(type: string) {
  const map: Record<string, string> = {
    'DISPENSE': 'success',
    'RETURN': 'warning',
    'STOCK_IN': 'primary',
    'STOCK_OUT': 'danger'
  }
  return map[type] || 'info'
}

function getTypeText(type: string) {
  const map: Record<string, string> = {
    'DISPENSE': '发药',
    'RETURN': '退药',
    'STOCK_IN': '入库',
    'STOCK_OUT': '出库'
  }
  return map[type] || type
}

async function loadRecords() {
  loading.value = true
  try {
    // 模拟数据
    records.value = [
      { transactionId: '1', drugName: '阿莫西林胶囊', type: 'DISPENSE', quantity: 2, operatorName: '张药剂师', transactionTime: '2026-06-30 10:00:00', remark: '' },
      { transactionId: '2', drugName: '布洛芬片', type: 'RETURN', quantity: 1, operatorName: '张药剂师', transactionTime: '2026-06-30 11:00:00', remark: '患者退药' },
      { transactionId: '3', drugName: '头孢克肟胶囊', type: 'STOCK_IN', quantity: 100, operatorName: '李药剂师', transactionTime: '2026-06-30 14:00:00', remark: '采购入库' },
      { transactionId: '4', drugName: '阿莫西林胶囊', type: 'STOCK_OUT', quantity: 10, operatorName: '张药剂师', transactionTime: '2026-06-30 15:00:00', remark: '调拨出库' }
    ]
    total.value = records.value.length
  } catch (error) {
    console.error('加载交易记录失败:', error)
  } finally {
    loading.value = false
  }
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
.tran-history { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.pagination-wrapper { margin-top: 20px; display: flex; justify-content: flex-end; }
.return-quantity { color: #f56c6c; }
</style>