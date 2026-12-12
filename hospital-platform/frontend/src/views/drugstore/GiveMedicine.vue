<template>
  <div class="give-medicine" v-loading="loading">
    <h2 class="page-title">药房发药</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>待发药处方列表</span>
          <el-button type="primary" :icon="Refresh" @click="loadPrescriptions">刷新</el-button>
        </div>
      </template>

      <el-table :data="prescriptions" stripe empty-text="暂无待发药处方">
        <el-table-column prop="prescriptionId" label="处方ID" width="120" />
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="doctorName" label="开方医生" width="100" />
        <el-table-column prop="drugName" label="药品名称" width="150" />
        <el-table-column prop="specification" label="规格" width="120" />
        <el-table-column prop="quantity" label="数量" width="80" />
        <el-table-column prop="unit" label="单位" width="80" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PENDING' ? 'warning' : 'success'">
              {{ row.status === 'PENDING' ? '待发药' : '已发药' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="dispense(row)" :disabled="row.status !== 'PENDING'">发药</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPendingDispense, dispensePrescription } from '../../api/clinical'
import { useUserStore } from '../../stores/user'

const userStore = useUserStore()
const loading = ref(false)
const prescriptions = ref<any[]>([])

async function loadPrescriptions() {
  loading.value = true
  try {
    const res = await getPendingDispense()
    prescriptions.value = res?.data || []
  } catch (error) {
    console.error('加载处方列表失败:', error)
  } finally {
    loading.value = false
  }
}

async function dispense(row: any) {
  await ElMessageBox.confirm('确认发药？', '提示', { type: 'warning' })
  
  try {
    await dispensePrescription({
      prescriptionId: row.prescriptionId,
      dispensedBy: userStore.userInfo?.userId?.toString() || ''
    })
    ElMessage.success('发药成功')
    loadPrescriptions()
  } catch (error) {
    console.error('发药失败:', error)
  }
}

onMounted(() => {
  loadPrescriptions()
})
</script>

<style scoped>
.give-medicine { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>