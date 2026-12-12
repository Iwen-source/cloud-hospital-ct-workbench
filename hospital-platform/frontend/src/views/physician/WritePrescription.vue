<template>
  <div class="write-prescription" v-loading="loading">
    <h2 class="page-title">开立处方</h2>

    <div class="prescription-workspace">
      <section class="prescription-main">
        <el-card shadow="hover" class="dashboard-card drug-selection-card">
          <template #header><span>药品选择</span></template>
          <div class="drug-toolbar">
            <el-input
              v-model="drugQuery.keyword"
              placeholder="搜索药品名称"
              clearable
              class="drug-filter"
            />
            <el-select v-model="drugQuery.category" placeholder="药品分类" clearable class="drug-filter">
              <el-option v-for="category in drugCategories" :key="category" :label="category" :value="category" />
            </el-select>
            <el-select v-model="drugQuery.stockStatus" placeholder="库存状态" clearable class="drug-filter">
              <el-option label="充足" value="充足" />
              <el-option label="库存不足" value="库存不足" />
              <el-option label="缺货" value="缺货" />
            </el-select>
          </div>
          <el-table :data="pagedDrugs" stripe empty-text="暂无药品" :height="drugTableHeight">
            <el-table-column prop="drugName" label="药品名称" min-width="170" show-overflow-tooltip />
            <el-table-column prop="drugType" label="分类" width="110" />
            <el-table-column prop="specification" label="规格" width="120" />
            <el-table-column prop="unit" label="单位" width="80" />
            <el-table-column prop="price" label="单价" width="100">
              <template #default="{ row }">
                <span>¥{{ row.price?.toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="drugStock" label="库存" width="110">
              <template #default="{ row }">
                <el-tag :type="stockTagType(row)" size="small">
                  {{ row.drugStock }} · {{ normalizeStockStatus(row) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="manufacturer" label="生产厂家" min-width="160" show-overflow-tooltip />
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button type="primary" size="small" :disabled="isOutOfStock(row)" @click="addDrug(row)">添加</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="drug-pagination">
            <span>共 {{ filteredDrugs.length }} 个药品</span>
            <el-pagination
              v-model:current-page="drugQuery.page"
              v-model:page-size="drugQuery.size"
              :total="filteredDrugs.length"
              :page-sizes="[10, 20, 30, 50]"
              layout="sizes, prev, pager, next"
            />
          </div>
        </el-card>

        <el-card shadow="hover" class="dashboard-card" style="margin-top: 20px">
          <template #header><span>处方药品</span></template>
          <el-table :data="prescriptionDrugs" stripe empty-text="暂无处方药品">
            <el-table-column prop="drugName" label="药品名称" width="150" />
            <el-table-column prop="specification" label="规格" width="120" />
            <el-table-column label="用量" width="120">
              <template #default="{ row }">
                <el-input v-model="row.dosage" placeholder="用量" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="频次" width="120">
              <template #default="{ row }">
                <el-select v-model="row.frequency" placeholder="频次" size="small">
                  <el-option label="每日一次" value="每日一次" />
                  <el-option label="每日两次" value="每日两次" />
                  <el-option label="每日三次" value="每日三次" />
                  <el-option label="需要时" value="需要时" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="天数" width="80">
              <template #default="{ row }">
                <el-input-number v-model="row.daysSupply" :min="1" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="数量" width="80">
              <template #default="{ row }">
                <el-input-number v-model="row.quantity" :min="1" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="用法">
              <template #default="{ row }">
                <el-input v-model="row.usageInstruction" placeholder="用法" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ $index }">
                <el-button type="danger" size="small" @click="removeDrug($index)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div style="text-align: right; margin-top: 16px">
            <el-button type="primary" :loading="submitting" @click="submitPrescription">提交处方</el-button>
          </div>
        </el-card>
      </section>
      
      <aside class="prescription-side">
        <el-card shadow="hover" class="dashboard-card">
          <template #header><span>患者信息</span></template>
          <div class="patient-info" v-if="patientInfo" v-loading="patientProfileLoading">
            <div class="info-item">
              <span class="label">姓名：</span>
              <span class="value">{{ displayPatientInfo.patientName || '未命名患者' }}</span>
            </div>
            <div class="info-item">
              <span class="label">性别：</span>
              <span class="value">{{ patientProfileError ? '读取失败' : displayPatientInfo.gender }}</span>
            </div>
            <div class="info-item">
              <span class="label">年龄：</span>
              <span class="value">{{ patientProfileError ? '读取失败' : formatAge(displayPatientInfo.age) }}</span>
            </div>
          </div>
          <el-empty v-else description="请选择患者" />
        </el-card>

        <PrescriptionAiPanel
          :key="prescriptionContextKey"
          :appointment-id="physicianStore.appointmentId"
          :record-id="physicianStore.recordId"
          :patient-info="displayPatientInfo"
          :drugs="drugs"
          :selected-drugs="prescriptionDrugs"
          @add-drug="addAiDrug"
          @replace-drug="replaceAiDrug"
          @clear-ai-drugs="clearAiPreselectDrugs"
        />
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getDrugStocks, addPrescription } from '../../api/clinical'
import { getPatientProfileById } from '../../api/auth'
import { usePhysicianStore } from '../../stores/physician'
import { buildPatientDisplayInfo, formatAge } from '../../utils/patientInfo'
import PrescriptionAiPanel from './components/PrescriptionAiPanel.vue'

const physicianStore = usePhysicianStore()
const loading = ref(false)
const submitting = ref(false)
const patientProfile = ref<any>(null)
const patientProfileLoading = ref(false)
const patientProfileError = ref(false)

const patientInfo = computed(() => physicianStore.patientInfo)
const displayPatientInfo = computed(() => buildPatientDisplayInfo(patientInfo.value, patientProfile.value))
const drugs = ref<any[]>([])
const prescriptionDrugs = ref<any[]>([])
const drugQuery = reactive({
  keyword: '',
  category: '',
  stockStatus: '',
  page: 1,
  size: 30
})
const drugTableHeight = 'clamp(560px, calc(100vh - 430px), 720px)'
const prescriptionContextKey = computed(() => [
  patientInfo.value?.patientId || '',
  physicianStore.appointmentId || '',
  physicianStore.recordId || ''
].join(':'))

function currentPrescriptionIdentity() {
  return {
    sourcePatientId: patientInfo.value?.patientId ? String(patientInfo.value.patientId) : '',
    sourceAppointmentId: physicianStore.appointmentId ? String(physicianStore.appointmentId) : '',
    sourceRecordId: physicianStore.recordId ? String(physicianStore.recordId) : ''
  }
}

function isCurrentPrescriptionDrug(drug: any) {
  const identity = currentPrescriptionIdentity()
  return String(drug?.sourcePatientId || '') === identity.sourcePatientId &&
    String(drug?.sourceAppointmentId || '') === identity.sourceAppointmentId &&
    String(drug?.sourceRecordId || '') === identity.sourceRecordId
}

function resetPrescriptionContext() {
  prescriptionDrugs.value = []
  submitting.value = false
}

function normalizeIncomingDrug(drug: any, source = 'manual') {
  const identity = currentPrescriptionIdentity()
  return {
    ...drug,
    drugId: String(drug.drugId || ''),
    drugName: drug.drugName || drug.drug?.drugName || '',
    specification: drug.specification || drug.drug?.specification || '',
    unit: drug.unit || drug.drug?.unit || '盒',
    source: drug.source || source,
    ...identity,
    dosage: drug.dosage || '',
    frequency: drug.frequency || '',
    daysSupply: Number(drug.daysSupply || 1),
    quantity: Number(drug.quantity || 1),
    usageInstruction: drug.usageInstruction || ''
  }
}

async function loadDrugs() {
  loading.value = true
  try {
    const res = await getDrugStocks()
    drugs.value = res?.data || []
  } catch (error) {
    console.error('加载药品列表失败:', error)
  } finally {
    loading.value = false
  }
}

async function loadPatientProfile(patientId: string | number | undefined) {
  patientProfile.value = null
  patientProfileError.value = false
  if (!patientId) return

  patientProfileLoading.value = true
  try {
    const res = await getPatientProfileById(patientId, { skipErrorHandler: true } as any)
    patientProfile.value = res?.data || null
    physicianStore.mergePatientInfo(buildPatientDisplayInfo(patientInfo.value, patientProfile.value))
  } catch (error) {
    patientProfileError.value = true
    console.warn('读取患者个人资料失败:', error)
  } finally {
    patientProfileLoading.value = false
  }
}

const drugCategories = computed(() => {
  return Array.from(new Set(drugs.value.map(drug => String(drug.drugType || '').trim()).filter(Boolean))).sort()
})

const filteredDrugs = computed(() => {
  const keyword = drugQuery.keyword.trim().toLowerCase()
  return drugs.value.filter(drug => {
    const nameMatched = !keyword || String(drug.drugName || '').toLowerCase().includes(keyword)
      || String(drug.genericName || '').toLowerCase().includes(keyword)
    const categoryMatched = !drugQuery.category || String(drug.drugType || '') === drugQuery.category
    const statusMatched = !drugQuery.stockStatus || normalizeStockStatus(drug) === drugQuery.stockStatus
    return nameMatched && categoryMatched && statusMatched
  })
})

const pagedDrugs = computed(() => {
  const start = (drugQuery.page - 1) * drugQuery.size
  return filteredDrugs.value.slice(start, start + drugQuery.size)
})

function normalizeStockStatus(drug: any) {
  const status = String(drug.stockStatus || '')
  if (status.includes('缺货') || Number(drug.drugStock || 0) <= 0) return '缺货'
  if (status.includes('不足') || status.includes('紧缺')) return '库存不足'
  return '充足'
}

function stockTagType(drug: any) {
  const status = normalizeStockStatus(drug)
  if (status === '充足') return 'success'
  if (status === '库存不足') return 'warning'
  return 'danger'
}

function isOutOfStock(drug: any) {
  return normalizeStockStatus(drug) === '缺货'
}

function addDrug(drug: any) {
  if (isOutOfStock(drug)) {
    ElMessage.warning(`${drug.drugName} 当前缺货，不能加入正式处方`)
    return
  }
  prescriptionDrugs.value = prescriptionDrugs.value.filter(item => isCurrentPrescriptionDrug(item))
  const normalized = normalizeIncomingDrug(drug, drug.source || 'manual')
  const exists = prescriptionDrugs.value.find(d => String(d.drugId) === String(normalized.drugId) && isCurrentPrescriptionDrug(d))
  if (exists) {
    ElMessage.warning('该药品已添加')
    return
  }
  prescriptionDrugs.value.push(normalized)
}

function addAiDrug(drug: any) {
  addDrug({
    ...drug,
    source: 'ai',
    ...currentPrescriptionIdentity()
  })
}

function replaceAiDrug(drug: any) {
  prescriptionDrugs.value = prescriptionDrugs.value.filter(item => isCurrentPrescriptionDrug(item))
  const normalized = normalizeIncomingDrug({ ...drug, source: 'ai' }, 'ai')
  const index = prescriptionDrugs.value.findIndex(d => String(d.drugId) === String(normalized.drugId) && isCurrentPrescriptionDrug(d))
  if (index >= 0) {
    if (prescriptionDrugs.value[index]?.source === 'manual') {
      ElMessage.warning('该药品已由医生手动添加，AI 不会覆盖手动用药')
      return
    }
    prescriptionDrugs.value[index] = normalized
    ElMessage.success('已替换预选药品用法用量')
    return
  }
  addAiDrug(normalized)
}

function clearAiPreselectDrugs() {
  const identity = currentPrescriptionIdentity()
  prescriptionDrugs.value = prescriptionDrugs.value.filter(drug => {
    if (drug.source !== 'ai') return true
    return !(
      String(drug.sourcePatientId || '') === identity.sourcePatientId &&
      String(drug.sourceAppointmentId || '') === identity.sourceAppointmentId &&
      String(drug.sourceRecordId || '') === identity.sourceRecordId
    )
  })
}

function removeDrug(index: number) {
  prescriptionDrugs.value.splice(index, 1)
}

async function submitPrescription() {
  if (!physicianStore.recordId) {
    ElMessage.warning('病历信息缺失，请从病历首页进入')
    return
  }
  const currentDrugs = prescriptionDrugs.value.filter(item => isCurrentPrescriptionDrug(item))
  if (currentDrugs.length !== prescriptionDrugs.value.length) {
    prescriptionDrugs.value = currentDrugs
  }
  if (currentDrugs.length === 0) {
    ElMessage.warning('请添加处方药品')
    return
  }
  const insufficient = currentDrugs.find(drug => Number(drug.drugStock || 0) < Number(drug.quantity || 1))
  if (insufficient) {
    ElMessage.warning(`${insufficient.drugName} 库存不足，不能提交处方`)
    return
  }

  submitting.value = true
  try {
    for (const drug of currentDrugs) {
      await addPrescription({
        recordId: physicianStore.recordId,
        drugId: drug.drugId,
        dosage: drug.dosage,
        frequency: drug.frequency,
        daysSupply: drug.daysSupply,
        quantity: drug.quantity,
        usageInstruction: drug.usageInstruction
      })
    }
    ElMessage.success('处方提交成功')
    prescriptionDrugs.value = []
  } catch (error) {
    console.error('提交处方失败:', error)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadDrugs()
})

watch(prescriptionContextKey, (newKey, oldKey) => {
  if (oldKey !== undefined && newKey !== oldKey) {
    resetPrescriptionContext()
  }
}, { immediate: true })

watch(
  () => patientInfo.value?.patientId,
  patientId => loadPatientProfile(patientId),
  { immediate: true }
)

watch(
  () => [drugQuery.keyword, drugQuery.category, drugQuery.stockStatus, drugQuery.size],
  () => {
    drugQuery.page = 1
  }
)
</script>

<style scoped>
.write-prescription { max-width: 1680px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.prescription-workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(390px, 420px);
  gap: 20px;
  align-items: start;
}
.prescription-main,
.prescription-side {
  min-width: 0;
}
.prescription-side {
  align-self: start;
  min-height: 0;
}
.prescription-side > .dashboard-card { margin-bottom: 16px; }
.drug-selection-card :deep(.el-card__body) {
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.drug-selection-card :deep(.el-table) {
  width: 100%;
}
.drug-selection-card :deep(.el-table__body-wrapper) {
  overflow-y: auto;
}
.drug-toolbar {
  flex-shrink: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 12px;
}
.drug-filter {
  width: 220px;
}
.drug-pagination {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
  color: #606266;
}
.patient-info { display: flex; flex-direction: column; gap: 12px; }
.info-item { display: flex; }
.info-item .label { color: #909399; width: 80px; }
.info-item .value { color: #303133; font-weight: 500; }
@media (max-width: 1180px) {
  .prescription-workspace {
    grid-template-columns: 1fr;
    align-items: start;
  }
  .prescription-side {
    align-self: auto;
    position: static;
  }
}
@media (max-width: 1440px) {
  .prescription-workspace {
    grid-template-columns: minmax(0, 1fr) minmax(370px, 400px);
    gap: 16px;
  }
  .drug-filter {
    width: 200px;
  }
}
@media (max-width: 1366px) {
  .write-prescription {
    max-width: none;
  }
  .prescription-workspace {
    grid-template-columns: minmax(0, 1fr) 380px;
    gap: 14px;
  }
  .drug-toolbar {
    gap: 8px;
  }
  .drug-filter {
    width: 180px;
  }
}
</style>
