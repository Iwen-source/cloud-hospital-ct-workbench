<template>
  <div class="cashier-register" v-loading="loading">
    <h2 class="page-title">挂号收费</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header><span>患者信息</span></template>
      <el-form :model="form" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="患者姓名" required>
              <el-input v-model="form.patientName" placeholder="请输入姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="手机号" required>
              <el-input v-model="form.phone" placeholder="请输入手机号" />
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

    <el-card shadow="hover" class="dashboard-card" style="margin-top: 16px">
      <template #header><span>选择排班</span></template>
      <el-form :model="form" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="就诊日期" required>
              <el-date-picker v-model="form.workDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" style="width: 100%" @change="loadSchedules" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="挂号级别" required>
              <el-select v-model="form.registLevelId" placeholder="选择级别" style="width: 100%" @change="loadSchedules">
                <el-option v-for="r in registLevels" :key="r.id" :label="`${r.registName}（¥${r.registFee}）`" :value="r.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="科室">
              <el-select v-model="form.deptId" placeholder="不限科室" clearable style="width: 100%" @change="loadSchedules">
                <el-option v-for="d in deptOptions" :key="d.deptId" :label="d.deptName" :value="d.deptId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-table :data="scheduleList" stripe v-loading="scheduleLoading" empty-text="暂无可用排班" @row-click="selectSchedule">
        <el-table-column prop="workDate" label="日期" width="110" />
        <el-table-column prop="timeSlotDesc" label="时段" width="80" />
        <el-table-column prop="doctorName" label="医生" width="100" />
        <el-table-column prop="doctorTitle" label="职称" width="100" />
        <el-table-column prop="deptName" label="科室" width="120" />
        <el-table-column prop="remainQuota" label="剩余号源" width="80" />
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-radio :value="row.scheduleId" v-model="selectedScheduleId" @change="selectSchedule(row)">&nbsp;</el-radio>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="hover" class="dashboard-card" style="margin-top: 16px">
      <template #header><span>结算信息</span></template>
      <el-form :model="form" label-width="120px">
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="结算类别" required>
              <el-select v-model="form.settleCategoryId" placeholder="选择结算类别" style="width: 100%">
                <el-option v-for="s in settleCategories" :key="s.id" :label="s.settleName" :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="收费方式" required>
              <el-select v-model="form.registMethod" placeholder="选择收费方式" style="width: 100%">
                <el-option label="现金" value="现金" />
                <el-option label="银行卡" value="银行卡" />
                <el-option label="医保卡" value="医保卡" />
                <el-option label="微信" value="微信" />
                <el-option label="支付宝" value="支付宝" />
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
      <div style="text-align: right; margin-top: 16px">
        <el-button type="primary" size="large" :loading="submitting" @click="handleRegister">确认挂号并收费</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getRegistLevelList, getBookingList, bookAppointment, getDeptList } from '../../api/appointment'
import { getSettleCategoryList } from '../../api/auth'
import type { RegistLevel, SettleCategory, Department, Schedule } from '../../types'

const loading = ref(false)
const scheduleLoading = ref(false)
const submitting = ref(false)
const selectedScheduleId = ref('')
const registLevels = ref<RegistLevel[]>([])
const settleCategories = ref<SettleCategory[]>([])
const deptOptions = ref<Department[]>([])
const scheduleList = ref<Schedule[]>([])

const form = reactive({
  patientName: '', phone: '', idCardNo: '',
  workDate: '', registLevelId: undefined as number | undefined,
  deptId: undefined as string | undefined,
  settleCategoryId: undefined as number | undefined,
  registMethod: '', isBook: '否'
})

async function loadSchedules() {
  const { workDate, registLevelId, deptId } = form
  if (!workDate || !registLevelId) { scheduleList.value = []; return }
  scheduleLoading.value = true
  try {
    const res = await getBookingList({
      page: 1,
      size: 100,
      scheduleDate: workDate,
      departmentId: deptId,
      sortBy: 'date',
      sortOrder: 'asc'
    })
    let list = res?.data?.content || []
    if (workDate) list = list.filter((s: any) => s.workDate === workDate)
    if (deptId) list = list.filter((s: any) => s.deptId === deptId)
    scheduleList.value = list
  } catch { scheduleList.value = [] } finally { scheduleLoading.value = false }
}

function selectSchedule(row: Schedule) {
  selectedScheduleId.value = row.scheduleId
}

async function handleRegister() {
  if (!form.patientName || !form.phone || !form.idCardNo) { ElMessage.warning('请填写患者信息'); return }
  if (!selectedScheduleId.value) { ElMessage.warning('请选择排班'); return }
  if (!form.settleCategoryId) { ElMessage.warning('请选择结算类别'); return }
  if (!form.registMethod) { ElMessage.warning('请选择收费方式'); return }

  submitting.value = true
  try {
    await bookAppointment({
      scheduleId: selectedScheduleId.value,
      patientId: '',
      registLevelId: form.registLevelId,
      settleCategoryId: form.settleCategoryId,
      isBook: form.isBook,
      registMethod: form.registMethod
    })
    ElMessage.success('挂号成功')
    // 重置表单
    form.patientName = ''; form.phone = ''; form.idCardNo = ''
    selectedScheduleId.value = ''
    scheduleList.value = []
  } catch (err) { console.error(err) } finally { submitting.value = false }
}

onMounted(async () => {
  try {
    const [regRes, settleRes, deptRes] = await Promise.all([
      getRegistLevelList(), getSettleCategoryList(), getDeptList()
    ])
    registLevels.value = regRes?.data || []
    settleCategories.value = settleRes?.data || []
    deptOptions.value = deptRes?.data || []
  } catch {}
})
</script>

<style scoped>
.cashier-register { max-width: 1200px; }
</style>
