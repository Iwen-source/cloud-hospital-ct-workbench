<template>
  <div class="inspection-request" v-loading="loading">
    <h2 class="page-title">检验申请</h2>

    <el-row :gutter="20">
      <el-col :span="16">
        <el-card shadow="hover" class="dashboard-card">
          <template #header><span>检验项目</span></template>
          <el-table :data="inspectionItems" stripe empty-text="暂无检验项目">
            <el-table-column prop="examName" label="检验名称" width="150" />
            <el-table-column prop="bodyPart" label="检验部位" width="120" />
            <el-table-column prop="price" label="价格" width="100">
              <template #default="{ row }">
                <span>¥{{ row.price?.toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="preparation" label="注意事项" />
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button type="primary" size="small" @click="addInspection(row)">添加</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card shadow="hover" class="dashboard-card" style="margin-top: 20px">
          <template #header><span>已选检验项目</span></template>
          <el-table :data="selectedItems" stripe empty-text="暂无已选项目">
            <el-table-column prop="examName" label="检验名称" width="150" />
            <el-table-column prop="bodyPart" label="检验部位" width="120" />
            <el-table-column prop="price" label="价格" width="100">
              <template #default="{ row }">
                <span>¥{{ row.price?.toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="详细部位" width="150">
              <template #default="{ row }">
                <el-input v-model="row.examPosition" placeholder="如：左手" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="备注">
              <template #default="{ row }">
                <el-input v-model="row.remark" placeholder="请输入备注" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ $index }">
                <el-button type="danger" size="small" @click="removeInspection($index)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div style="text-align: right; margin-top: 16px">
            <span style="margin-right: 20px; font-weight: 600">总计：¥{{ totalPrice.toFixed(2) }}</span>
            <el-button type="primary" :loading="submitting" @click="submitInspectionRequest">提交申请</el-button>
          </div>
        </el-card>
      </el-col>
      
      <el-col :span="8">
        <el-card shadow="hover" class="dashboard-card">
          <template #header><span>患者信息</span></template>
          <div class="patient-info" v-if="patientInfo">
            <div class="info-item">
              <span class="label">姓名：</span>
              <span class="value">{{ patientInfo.patientName }}</span>
            </div>
            <div class="info-item">
              <span class="label">性别：</span>
              <span class="value">{{ displayPatientInfo.gender }}</span>
            </div>
            <div class="info-item">
              <span class="label">年龄：</span>
              <span class="value">{{ formatAge(displayPatientInfo.age) }}</span>
            </div>
          </div>
          <el-empty v-else description="请选择患者" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getExamItemsByType, addExamOrder } from '../../api/clinical'
import { usePhysicianStore } from '../../stores/physician'
import { buildPatientDisplayInfo, formatAge } from '../../utils/patientInfo'

const physicianStore = usePhysicianStore()
const loading = ref(false)
const submitting = ref(false)

const patientInfo = computed(() => physicianStore.patientInfo)
const displayPatientInfo = computed(() => buildPatientDisplayInfo(patientInfo.value))
const inspectionItems = ref<any[]>([])
const selectedItems = ref<any[]>([])

const totalPrice = computed(() => {
  return selectedItems.value.reduce((sum, item) => sum + (item.price || 0), 0)
})

async function loadInspectionItems() {
  loading.value = true
  try {
    const res = await getExamItemsByType('LAB')
    inspectionItems.value = res?.data || []
  } catch (error) {
    console.error('加载检验项目失败:', error)
  } finally {
    loading.value = false
  }
}

function addInspection(item: any) {
  const exists = selectedItems.value.find(i => i.examItemId === item.examItemId)
  if (exists) {
    ElMessage.warning('该项目已添加')
    return
  }
  selectedItems.value.push({
    ...item,
    remark: ''
  })
}

function removeInspection(index: number) {
  selectedItems.value.splice(index, 1)
}

async function submitInspectionRequest() {
  if (!physicianStore.recordId) {
    ElMessage.warning('病历信息缺失，请从病历首页进入')
    return
  }
  if (selectedItems.value.length === 0) {
    ElMessage.warning('请添加检验项目')
    return
  }

  const invalidItem = selectedItems.value.find(item => !item.examItemId)
  if (invalidItem) {
    ElMessage.warning('存在无效的检验项目，请移除后重试')
    return
  }

  submitting.value = true
  try {
    for (const item of selectedItems.value) {
      await addExamOrder({
        recordId: physicianStore.recordId,
        examItemId: Number(item.examItemId),
        examNotes: item.remark || '',
        examPosition: item.examPosition || '',
        remark: item.remark || ''
      })
    }
    ElMessage.success('检验申请提交成功')
    selectedItems.value = []
  } catch (error) {
    console.error('提交检验申请失败:', error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadInspectionItems()
})
</script>

<style scoped>
.inspection-request { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.patient-info { display: flex; flex-direction: column; gap: 12px; }
.info-item { display: flex; }
.info-item .label { color: #909399; width: 80px; }
.info-item .value { color: #303133; font-weight: 500; }
</style>
