<template>
  <div class="dispense">
    <h2 class="page-title">药房发药</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>待发药列表</span>
          <el-button size="small" @click="loadData"><el-icon><Refresh /></el-icon> 刷新</el-button>
        </div>
      </template>
      <el-table :data="pendingList" stripe v-loading="loading" empty-text="暂无待发药处方">
        <el-table-column prop="patientName" label="患者" width="100" />
        <el-table-column prop="doctorName" label="开方医生" width="100" />
        <el-table-column prop="drugName" label="药品" width="140" />
        <el-table-column prop="dosage" label="剂量" width="80" />
        <el-table-column prop="frequency" label="频次" width="100" />
        <el-table-column prop="quantity" label="数量" width="60" />
        <el-table-column prop="drugState" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.drugState === 'DISPENSED' ? 'success' : 'warning'" size="small">
              {{ row.drugState === 'DISPENSED' ? '已发药' : '待发药' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-popconfirm title="确认发药？" @confirm="handleDispense(row)">
              <template #reference>
                <el-button type="primary" size="small" :disabled="row.drugState === 'DISPENSED'">发药</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { getPendingDispense, dispensePrescription } from '../../api/clinical'

const loading = ref(false)
const pendingList = ref<any[]>([])

async function loadData() {
  loading.value = true
  try {
    const res = await getPendingDispense()
    pendingList.value = res?.data || []
  } catch { pendingList.value = [] } finally { loading.value = false }
}

async function handleDispense(row: any) {
  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    await dispensePrescription({
      prescriptionId: row.prescriptionId,
      dispensedBy: userInfo.userId || ''
    })
    ElMessage.success('发药成功')
    loadData()
  } catch (err) { console.error(err) }
}

onMounted(loadData)
</script>

<style scoped>
.dispense { max-width: 1200px; }
</style>
