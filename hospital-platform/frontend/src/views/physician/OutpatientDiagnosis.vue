<template>
  <div class="outpatient-diagnosis" v-loading="loading">
    <h2 class="page-title">门诊确诊</h2>

    <el-row :gutter="20">
      <el-col :span="16">
        <el-card shadow="hover" class="dashboard-card">
          <template #header><span>确诊信息</span></template>
          <el-form :model="diagnosisForm" label-width="100px">
            <el-form-item label="主诊断" required>
              <el-input v-model="diagnosisForm.diagnosis" placeholder="请输入主诊断" />
            </el-form-item>
            <el-form-item label="辅助诊断">
              <el-input v-model="diagnosisForm.secondaryDiagnosis" placeholder="请输入辅助诊断" />
            </el-form-item>
            <el-form-item label="诊断说明">
              <el-input v-model="diagnosisForm.diagnosisNote" type="textarea" :rows="3" placeholder="请输入诊断说明" />
            </el-form-item>
            <el-form-item label="治疗方案">
              <el-input v-model="diagnosisForm.treatmentPlan" type="textarea" :rows="3" placeholder="请输入治疗方案" />
            </el-form-item>
            <el-form-item label="注意事项">
              <el-input v-model="diagnosisForm.cautions" type="textarea" :rows="2" placeholder="请输入注意事项" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveDiagnosis">保存确诊</el-button>
              <el-button @click="resetForm">重置</el-button>
            </el-form-item>
          </el-form>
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
            <div class="info-item">
              <span class="label">科室：</span>
              <span class="value">{{ patientInfo.deptName }}</span>
            </div>
            <div class="info-item">
              <span class="label">医生：</span>
              <span class="value">{{ patientInfo.doctorName }}</span>
            </div>
          </div>
          <el-empty v-else description="请选择患者" />
        </el-card>

        <el-card shadow="hover" class="dashboard-card" style="margin-top: 20px">
          <template #header><span>病历摘要</span></template>
          <div class="record-summary" v-if="recordSummary">
            <div class="summary-item">
              <span class="label">主诉：</span>
              <span class="value">{{ recordSummary.chiefComplaint }}</span>
            </div>
            <div class="summary-item">
              <span class="label">现病史：</span>
              <span class="value">{{ recordSummary.presentIllness }}</span>
            </div>
            <div class="summary-item">
              <span class="label">诊断：</span>
              <span class="value">{{ recordSummary.diagnosis }}</span>
            </div>
          </div>
          <el-empty v-else description="暂无病历信息" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getRecordByAppointment, updateMedicalRecord } from '../../api/clinical'
import { usePhysicianStore } from '../../stores/physician'
import { buildPatientDisplayInfo, formatAge } from '../../utils/patientInfo'

const physicianStore = usePhysicianStore()
const loading = ref(false)
const saving = ref(false)

const patientInfo = computed(() => physicianStore.patientInfo)
const displayPatientInfo = computed(() => buildPatientDisplayInfo(patientInfo.value))
const recordSummary = ref<any>(null)

const diagnosisForm = reactive({
  diagnosis: '',
  secondaryDiagnosis: '',
  diagnosisNote: '',
  treatmentPlan: '',
  cautions: ''
})

async function loadRecord() {
  if (!physicianStore.appointmentId) return
  
  loading.value = true
  try {
    const res = await getRecordByAppointment(physicianStore.appointmentId)
    if (res?.data) {
      const record = res.data
      recordSummary.value = {
        chiefComplaint: record.chiefComplaint,
        presentIllness: record.presentIllness,
        diagnosis: record.diagnosis
      }
      diagnosisForm.diagnosis = record.diagnosis || ''
    }
  } catch (error) {
    console.error('加载病历失败:', error)
  } finally {
    loading.value = false
  }
}

async function saveDiagnosis() {
  if (!diagnosisForm.diagnosis) {
    ElMessage.warning('请输入主诊断')
    return
  }

  saving.value = true
  try {
    await updateMedicalRecord({
      appointmentId: physicianStore.appointmentId,
      diagnosis: diagnosisForm.diagnosis,
      secondaryDiagnosis: diagnosisForm.secondaryDiagnosis,
      diagnosisNote: diagnosisForm.diagnosisNote,
      treatmentPlan: diagnosisForm.treatmentPlan,
      cautions: diagnosisForm.cautions,
      status: 'DIAGNOSED'
    })
    ElMessage.success('确诊保存成功')
  } catch (error) {
    console.error('保存确诊失败:', error)
  } finally {
    saving.value = false
  }
}

function resetForm() {
  diagnosisForm.diagnosis = ''
  diagnosisForm.secondaryDiagnosis = ''
  diagnosisForm.diagnosisNote = ''
  diagnosisForm.treatmentPlan = ''
  diagnosisForm.cautions = ''
}

onMounted(() => {
  loadRecord()
})
</script>

<style scoped>
.outpatient-diagnosis { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.patient-info, .record-summary { display: flex; flex-direction: column; gap: 12px; }
.info-item, .summary-item { display: flex; }
.info-item .label, .summary-item .label { color: #909399; width: 80px; }
.info-item .value, .summary-item .value { color: #303133; font-weight: 500; }
</style>
