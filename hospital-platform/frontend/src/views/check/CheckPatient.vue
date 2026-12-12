<template>
  <div class="check-patient" v-loading="loading">
    <h2 class="page-title">患者录入</h2>

    <el-row :gutter="20">
      <el-col :span="16">
        <el-card shadow="hover" class="dashboard-card">
          <template #header><span>患者信息录入</span></template>
          <el-form :model="patientForm" label-width="100px">
            <el-row :gutter="20">
              <el-col :span="12">
                <el-form-item label="患者姓名" required>
                  <el-input v-model="patientForm.patientName" placeholder="请输入患者姓名" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="性别" required>
                  <el-select v-model="patientForm.gender" placeholder="请选择性别" style="width: 100%">
                    <el-option label="男" value="男" />
                    <el-option label="女" value="女" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
            <el-row :gutter="20">
              <el-col :span="12">
                <el-form-item label="年龄" required>
                  <el-input-number v-model="patientForm.age" :min="0" :max="150" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="手机号" required>
                  <el-input v-model="patientForm.phone" placeholder="请输入手机号" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-row :gutter="20">
              <el-col :span="12">
                <el-form-item label="身份证号">
                  <el-input v-model="patientForm.idCard" placeholder="请输入身份证号" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="检查项目" required>
                  <el-select v-model="patientForm.examItemId" placeholder="请选择检查项目" style="width: 100%">
                    <el-option v-for="item in examItems" :key="item.examItemId" :label="item.examName" :value="item.examItemId" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
            <el-form-item label="检查备注">
              <el-input v-model="patientForm.examNotes" type="textarea" :rows="2" placeholder="请输入检查备注" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="submitting" @click="submitPatient">提交录入</el-button>
              <el-button @click="resetForm">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
      
      <el-col :span="8">
        <el-card shadow="hover" class="dashboard-card">
          <template #header><span>录入说明</span></template>
          <div class="instructions">
            <p>1. 请准确填写患者基本信息</p>
            <p>2. 选择对应的检查项目</p>
            <p>3. 提交后将生成检查申请单</p>
            <p>4. 患者可凭申请单进行检查</p>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getExamItems, addExamOrder } from '../../api/clinical'
import { useUserStore } from '../../stores/user'

const userStore = useUserStore()
const loading = ref(false)
const submitting = ref(false)
const examItems = ref<any[]>([])

const patientForm = reactive({
  patientName: '',
  gender: '',
  age: 0,
  phone: '',
  idCard: '',
  examItemId: null as number | null,
  examNotes: ''
})

async function loadExamItems() {
  loading.value = true
  try {
    const res = await getExamItems()
    examItems.value = res?.data || []
  } catch (error) {
    console.error('加载检查项目失败:', error)
  } finally {
    loading.value = false
  }
}

async function submitPatient() {
  if (!patientForm.patientName || !patientForm.gender || !patientForm.age || !patientForm.phone || !patientForm.examItemId) {
    ElMessage.warning('请填写必填项')
    return
  }

  submitting.value = true
  try {
    await addExamOrder({
      recordId: '0', // 临时ID
      examItemId: patientForm.examItemId,
      examNotes: patientForm.examNotes
    })
    ElMessage.success('患者录入成功')
    resetForm()
  } catch (error) {
    console.error('患者录入失败:', error)
  } finally {
    submitting.value = false
  }
}

function resetForm() {
  patientForm.patientName = ''
  patientForm.gender = ''
  patientForm.age = 0
  patientForm.phone = ''
  patientForm.idCard = ''
  patientForm.examItemId = null
  patientForm.examNotes = ''
}

onMounted(() => {
  loadExamItems()
})
</script>

<style scoped>
.check-patient { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.instructions { color: #606266; line-height: 1.8; }
.instructions p { margin: 0 0 8px; }
</style>