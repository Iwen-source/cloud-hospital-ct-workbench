<template>
  <div class="medical-records">
    <h2 class="page-title">电子病历</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <span>病历列表</span>
      </template>
      <el-table :data="records" stripe v-loading="loading" empty-text="暂无病历记录" @row-click="viewDetail">
        <el-table-column prop="recordId" label="病历号" width="100" />
        <el-table-column prop="doctorName" label="医生" width="100" />
        <el-table-column prop="diagnosis" label="诊断" min-width="200" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'COMPLETED' ? 'success' : 'warning'" size="small">
              {{ row.status === 'COMPLETED' ? '已完成' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click.stop="viewDetail(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 病历详情对话框 -->
    <el-dialog v-model="detailVisible" title="病历详情" width="800px" top="5vh">
      <template v-if="currentRecord">
        <el-descriptions :column="2" border style="margin-bottom: 16px">
          <el-descriptions-item label="病历号">{{ currentRecord.recordId }}</el-descriptions-item>
          <el-descriptions-item label="医生">{{ currentRecord.doctorName }}</el-descriptions-item>
          <el-descriptions-item label="主诉" :span="2">{{ currentRecord.chiefComplaint }}</el-descriptions-item>
          <el-descriptions-item label="现病史" :span="2">{{ currentRecord.presentIllness }}</el-descriptions-item>
          <el-descriptions-item label="既往史" :span="2">{{ currentRecord.pastHistory }}</el-descriptions-item>
          <el-descriptions-item label="诊断" :span="2">
            <el-tag type="primary">{{ currentRecord.diagnosis }}</el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <el-tabs>
          <el-tab-pane label="处方">
            <el-table :data="currentRecord.prescriptions" stripe empty-text="暂无处方">
              <el-table-column prop="drugName" label="药品" width="140" />
              <el-table-column prop="dosage" label="剂量" width="80" />
              <el-table-column prop="frequency" label="频次" width="100" />
              <el-table-column prop="usageInstruction" label="用法" width="140" />
              <el-table-column prop="daysSupply" label="天数" width="60" />
              <el-table-column prop="quantity" label="数量" width="60" />
            </el-table>
          </el-tab-pane>
          <el-tab-pane label="检查项目">
            <el-table :data="currentRecord.examOrders" stripe empty-text="暂无检查项目">
              <el-table-column prop="examName" label="检查项目" width="160" />
              <el-table-column prop="deptName" label="科室" width="100" />
              <el-table-column prop="status" label="状态" width="80">
                <template #default="{ row }">
                  <el-tag :type="row.status === 'COMPLETED' ? 'success' : 'warning'" size="small">
                    {{ row.status === 'COMPLETED' ? '已完成' : '已开单' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="resultSummary" label="结果摘要" min-width="200" show-overflow-tooltip />
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getPatientRecords, getPrescriptions, getExamOrders } from '../../api/clinical'
import type { MedicalRecord } from '../../types'

const loading = ref(false)
const records = ref<MedicalRecord[]>([])

const detailVisible = ref(false)
const currentRecord = ref<MedicalRecord | null>(null)

async function loadData() {
  loading.value = true
  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    const patientId = userInfo.userId || ''
    if (!patientId) { loading.value = false; return }
    const res = await getPatientRecords(patientId)
    const data = res.data
    if (Array.isArray(data)) {
      records.value = data
    } else if (data?.content) {
      records.value = data.content
    }
  } catch (err) {
    console.error(err)
  } finally {
    loading.value = false
  }
}

async function viewDetail(row: MedicalRecord) {
  currentRecord.value = row
  detailVisible.value = true
  // 加载处方和检查
  if (row.recordId) {
    try {
      const [rxRes, examRes] = await Promise.all([
        getPrescriptions(row.recordId),
        getExamOrders(row.recordId)
      ])
      const rxData = rxRes.data
      const examData = examRes.data
      currentRecord.value = {
        ...row,
        prescriptions: Array.isArray(rxData) ? rxData : rxData?.content || [],
        examOrders: Array.isArray(examData) ? examData : examData?.content || []
      }
    } catch {}
  }
}

onMounted(loadData)
</script>

<style scoped>
.medical-records {
  max-width: 1200px;
}
</style>
