<template>
  <div class="patient-profile-page">
    <div class="profile-header">
      <div>
        <h2 class="page-title">个人信息</h2>
        <p class="page-subtitle">维护基础健康资料，医生接诊时可作为病历书写和诊疗建议参考。</p>
      </div>
      <el-button type="primary" :loading="saving" @click="saveProfile">保存资料</el-button>
    </div>

    <el-card shadow="never" class="profile-card" v-loading="loading">
      <el-form :model="form" label-position="top" class="profile-form">
        <section class="form-section">
          <div class="section-title">基础信息</div>
          <el-row :gutter="16">
            <el-col :xs="24" :md="8">
              <el-form-item label="姓名">
                <el-input v-model="form.patientName" placeholder="请输入姓名" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="联系电话">
                <el-input v-model="form.phone" placeholder="请输入联系电话" maxlength="11" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="性别">
                <el-select v-model="form.gender" placeholder="请选择性别" clearable>
                  <el-option label="男" value="男" />
                  <el-option label="女" value="女" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="出生日期">
                <el-date-picker
                  v-model="form.birthday"
                  value-format="YYYY-MM-DD"
                  type="date"
                  placeholder="请选择出生日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="年龄">
                <el-input :model-value="ageText" disabled placeholder="由出生日期自动计算" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="血型">
                <el-select v-model="form.bloodType" placeholder="请选择血型" clearable>
                  <el-option label="A" value="A" />
                  <el-option label="B" value="B" />
                  <el-option label="AB" value="AB" />
                  <el-option label="O" value="O" />
                  <el-option label="RH+" value="RH+" />
                  <el-option label="RH-" value="RH-" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="身高">
                <el-input-number v-model="form.heightCm" :min="0" :max="260" :precision="1" controls-position="right" />
                <span class="unit">cm</span>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="体重">
                <el-input-number v-model="form.weightKg" :min="0" :max="500" :precision="1" controls-position="right" />
                <span class="unit">kg</span>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="紧急联系人电话">
                <el-input v-model="form.emergencyContact" placeholder="请输入紧急联系人电话" />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="家庭住址">
                <el-input v-model="form.homeAddress" placeholder="请输入家庭住址" />
              </el-form-item>
            </el-col>
          </el-row>
        </section>

        <section class="form-section">
          <div class="section-title">健康资料</div>
          <el-row :gutter="16">
            <el-col :xs="24" :md="12">
              <el-form-item label="既往病史">
                <el-input v-model="form.pastHistory" type="textarea" :rows="4" placeholder="如高血压、糖尿病、手术史等" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item label="过敏史">
                <el-input v-model="form.allergyHistory" type="textarea" :rows="4" placeholder="如药物、食物、造影剂过敏等" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item label="家族病史">
                <el-input v-model="form.familyHistory" type="textarea" :rows="4" placeholder="请输入家族病史" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item label="当前用药情况">
                <el-input v-model="form.currentMedication" type="textarea" :rows="4" placeholder="请输入长期或近期用药" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item label="慢性病情况">
                <el-input v-model="form.chronicDisease" type="textarea" :rows="4" placeholder="请输入慢性病管理情况" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item label="备注">
                <el-input v-model="form.remark" type="textarea" :rows="4" placeholder="其他需要医生了解的信息" />
              </el-form-item>
            </el-col>
          </el-row>
        </section>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getPatientInfo, patientUpdateInfo } from '../../api/auth'
import type { PatientUpdateRequest } from '../../types'

const loading = ref(false)
const saving = ref(false)

const form = reactive<PatientUpdateRequest>({
  patientName: '',
  phone: '',
  emergencyContact: '',
  birthday: '',
  gender: '',
  heightCm: undefined,
  weightKg: undefined,
  bloodType: '',
  allergyHistory: '',
  pastHistory: '',
  familyHistory: '',
  currentMedication: '',
  chronicDisease: '',
  homeAddress: '',
  remark: ''
})

const ageText = computed(() => {
  const age = calculateAge(form.birthday)
  return age === null ? '' : `${age} 岁`
})

function calculateAge(birthday?: string) {
  if (!birthday) return null
  const birth = new Date(birthday)
  if (Number.isNaN(birth.getTime())) return null
  const today = new Date()
  let age = today.getFullYear() - birth.getFullYear()
  const monthDiff = today.getMonth() - birth.getMonth()
  if (monthDiff < 0 || (monthDiff === 0 && today.getDate() < birth.getDate())) {
    age -= 1
  }
  return age >= 0 ? age : null
}

function applyProfile(data: any) {
  form.patientName = data?.patientName || data?.realName || ''
  form.phone = data?.phone || ''
  form.emergencyContact = data?.emergencyContact || ''
  form.birthday = data?.birthday || ''
  form.gender = data?.gender || ''
  form.heightCm = data?.heightCm ?? undefined
  form.weightKg = data?.weightKg ?? undefined
  form.bloodType = data?.bloodType || ''
  form.allergyHistory = data?.allergyHistory || ''
  form.pastHistory = data?.pastHistory || ''
  form.familyHistory = data?.familyHistory || ''
  form.currentMedication = data?.currentMedication || ''
  form.chronicDisease = data?.chronicDisease || ''
  form.homeAddress = data?.homeAddress || ''
  form.remark = data?.remark || ''
}

function buildPayload(): PatientUpdateRequest {
  return {
    ...form,
    heightCm: form.heightCm === null ? undefined : form.heightCm,
    weightKg: form.weightKg === null ? undefined : form.weightKg
  }
}

async function loadProfile() {
  loading.value = true
  try {
    const res = await getPatientInfo()
    applyProfile(res.data || {})
  } catch (error) {
    console.error('加载患者个人信息失败:', error)
    ElMessage.error('个人信息加载失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  saving.value = true
  try {
    await patientUpdateInfo(buildPayload(), { skipErrorHandler: true } as any)
    ElMessage.success('个人信息已保存')
    await loadProfile()
  } catch (error) {
    console.error('保存患者个人信息失败:', error)
    ElMessage.error('个人信息保存失败，请检查内容后重试')
  } finally {
    saving.value = false
  }
}

onMounted(loadProfile)
</script>

<style scoped>
.patient-profile-page {
  display: grid;
  gap: 18px;
}

.profile-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-title {
  margin: 0;
  font-size: 28px;
  color: #1f2937;
  font-weight: 800;
}

.page-subtitle {
  margin: 6px 0 0;
  color: #64748b;
  font-size: 14px;
}

.profile-card {
  border-radius: 10px;
  border: 1px solid var(--border-light);
}

.form-section {
  padding: 18px;
  border: 1px solid #dcebf1;
  border-radius: 10px;
  background: #ffffff;
}

.form-section + .form-section {
  margin-top: 16px;
}

.section-title {
  margin-bottom: 14px;
  color: #16384a;
  font-size: 16px;
  font-weight: 800;
}

.unit {
  margin-left: 8px;
  color: #64748b;
}

.profile-form :deep(.el-select),
.profile-form :deep(.el-input-number) {
  width: 100%;
}

.profile-form :deep(.el-textarea__inner),
.profile-form :deep(.el-input__wrapper) {
  border-radius: 8px;
}
</style>
