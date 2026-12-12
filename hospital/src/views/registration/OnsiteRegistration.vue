<template>
  <div class="onsite-registration" v-loading="loading">
    <h2 class="page-title">窗口挂号</h2>

    <!-- 患者信息 -->
    <el-card shadow="hover" class="dashboard-card">
      <template #header><span>患者信息</span></template>
      <el-form :model="form" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="手机号" required>
              <div style="display: flex; gap: 8px; width: 100%">
                <el-input v-model="form.phone" placeholder="请输入手机号" style="flex: 1" />
                <el-button type="primary" @click="findPatient" :loading="finding">查询</el-button>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="患者姓名" required>
              <el-input v-model="form.patientName" placeholder="请输入姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="身份证号" required>
              <el-input v-model="form.idCardNo" placeholder="请输入身份证号" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </el-card>

    <!-- 排班选择 -->
    <el-card shadow="hover" class="dashboard-card" style="margin-top: 16px">
      <template #header><span>选择排班</span></template>
      <el-form :model="form" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="就诊日期">
              <el-date-picker v-model="form.workDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" style="width: 100%" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="科室">
              <el-select v-model="form.deptId" placeholder="不限科室" clearable style="width: 100%">
                <el-option v-for="d in deptOptions" :key="d.deptId" :label="d.deptName" :value="d.deptId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-table :data="filteredSchedules" stripe v-loading="scheduleLoading" empty-text="暂无可用排班">
        <el-table-column prop="workDate" label="日期" width="110" />
        <el-table-column prop="timeSlotDesc" label="时段" width="80" />
        <el-table-column prop="doctorName" label="医生" width="100" />
        <el-table-column prop="doctorTitle" label="职称" width="100" />
        <el-table-column prop="deptName" label="科室" width="120" />
        <el-table-column prop="registName" label="号别" width="120">
          <template #default="{ row }">
            <el-tag size="small">{{ row.registName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="费用" width="100">
          <template #default="{ row }">
            <span class="fee-text">¥{{ row.registFee?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="remainQuota" label="剩余号源" width="100">
          <template #default="{ row }">
            <el-tag :type="row.remainQuota > 5 ? 'success' : row.remainQuota > 0 ? 'warning' : 'danger'" size="small">
              {{ row.remainQuota }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-radio 
              :value="row.scheduleId" 
              v-model="selectedScheduleId" 
              :disabled="row.remainQuota <= 0"
              @change="selectSchedule(row)"
            >&nbsp;</el-radio>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 结算信息 -->
    <el-card shadow="hover" class="dashboard-card" style="margin-top: 16px">
      <template #header><span>结算信息</span></template>
      <el-form :model="form" label-width="120px">
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="结算类别">
              <el-select v-model="form.settleCategoryId" placeholder="选择结算类别" style="width: 100%">
                <el-option v-for="s in settleCategories" :key="s.id" :label="s.settleName" :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="支付方式" required>
              <el-select v-model="form.registMethod" placeholder="选择支付方式" style="width: 100%">
                <el-option label="现金" value="CASH" />
                <el-option label="银行卡" value="CARD" />
                <el-option label="微信支付" value="WECHAT" />
                <el-option label="支付宝" value="ALIPAY" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="病历本">
              <el-radio-group v-model="form.isBook">
                <el-radio value="是">需要</el-radio>
                <el-radio value="否">不需要</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <!-- 费用汇总 -->
      <div class="fee-summary" v-if="selectedSchedule">
        <span>挂号费用：</span>
        <span class="fee-total">¥{{ selectedSchedule.registFee?.toFixed(2) }}</span>
      </div>

      <div style="text-align: right; margin-top: 16px">
        <el-button type="primary" size="large" :loading="submitting" @click="handleRegister">确认挂号</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getScheduleList, getDeptList } from '../../api/appointment'
import { getSettleCategoryList } from '../../api/auth'
import { patientRegister } from '../../api/auth'
import request from '../../api/request'
import type { Department, Schedule } from '../../types'

const loading = ref(false)
const finding = ref(false)
const scheduleLoading = ref(false)
const submitting = ref(false)
const patientId = ref('')
const selectedScheduleId = ref('')
const selectedSchedule = ref<Schedule | null>(null)
const settleCategories = ref<any[]>([])
const deptOptions = ref<Department[]>([])
const scheduleList = ref<Schedule[]>([])

const form = reactive({
  phone: '',
  patientName: '',
  idCardNo: '',
  workDate: '',
  deptId: undefined as string | undefined,
  settleCategoryId: undefined as number | undefined,
  registMethod: 'CASH',
  isBook: '否'
})

const filteredSchedules = computed(() => {
  let list = scheduleList.value
  if (form.workDate) {
    list = list.filter(s => s.workDate === form.workDate)
  }
  if (form.deptId) {
    list = list.filter(s => s.deptId === form.deptId)
  }
  return list
})

// 查询患者
async function findPatient() {
  if (!form.phone) {
    ElMessage.warning('请输入手机号')
    return
  }
  finding.value = true
  try {
    const res = await request.get(`/auth-service/internal/patient/phone/${form.phone}`)
    if (res?.data) {
      patientId.value = res.data.patientId
      form.patientName = res.data.patientName || ''
      form.idCardNo = res.data.idCardNo || ''
      ElMessage.success('患者查询成功')
    }
  } catch (error: any) {
    if (error?.response?.status === 404) {
      ElMessage.info('患者不存在，请填写信息后自动注册')
      patientId.value = ''
    } else {
      console.error('查询患者失败:', error)
    }
  } finally {
    finding.value = false
  }
}

// 自动注册患者
async function autoRegister(): Promise<string | null> {
  try {
    await patientRegister({
      phone: form.phone,
      password: '123456',
      realName: form.patientName,
      idCardNo: form.idCardNo,
      userType: 'PATIENT'
    })
    // 重新查询获取 patientId
    const res = await request.get(`/auth-service/internal/patient/phone/${form.phone}`)
    return res?.data?.patientId || null
  } catch (error) {
    console.error('自动注册失败:', error)
    return null
  }
}

function selectSchedule(row: Schedule) {
  selectedScheduleId.value = row.scheduleId
  selectedSchedule.value = row
}

// 提交挂号
async function handleRegister() {
  if (!form.phone) { ElMessage.warning('请输入手机号'); return }
  if (!form.patientName) { ElMessage.warning('请输入患者姓名'); return }
  if (!form.idCardNo) { ElMessage.warning('请输入身份证号'); return }
  if (!selectedScheduleId.value) { ElMessage.warning('请选择排班'); return }
  if (!form.registMethod) { ElMessage.warning('请选择支付方式'); return }

  // 如果没有 patientId，先自动注册
  if (!patientId.value) {
    const id = await autoRegister()
    if (!id) {
      ElMessage.error('患者注册失败，请检查信息')
      return
    }
    patientId.value = id
  }

  submitting.value = true
  try {
    await request.post('/appointment-service/booking/walk-in', {
      scheduleId: selectedScheduleId.value,
      patientId: patientId.value,
      settleCategoryId: form.settleCategoryId,
      registMethod: form.registMethod,
      isBook: form.isBook
    })
    ElMessage.success('挂号成功')
    // 重置表单
    form.phone = ''
    form.patientName = ''
    form.idCardNo = ''
    selectedScheduleId.value = ''
    selectedSchedule.value = null
    patientId.value = ''
    loadSchedules()
  } catch (err) {
    console.error('挂号失败:', err)
  } finally {
    submitting.value = false
  }
}

async function loadSchedules() {
  scheduleLoading.value = true
  try {
    const res = await getScheduleList()
    scheduleList.value = res?.data?.content || res?.data || []
  } catch {
    scheduleList.value = []
  } finally {
    scheduleLoading.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    const [settleRes, deptRes] = await Promise.all([
      getSettleCategoryList(),
      getDeptList()
    ])
    settleCategories.value = settleRes?.data || []
    deptOptions.value = deptRes?.data || []
  } catch {}
  loading.value = false
  loadSchedules()
})
</script>

<style scoped>
.onsite-registration { max-width: 1200px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.fee-text { color: #f56c6c; font-weight: 600; }
.fee-summary {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 16px;
  font-size: 16px;
}
.fee-total {
  font-size: 24px;
  font-weight: 700;
  color: #f56c6c;
}
</style>
