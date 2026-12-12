<template>
  <div class="consultation">
    <h2 class="page-title">问诊</h2>

    <el-row :gutter="20">
      <el-col :span="14">
        <el-card shadow="hover" class="dashboard-card" style="margin-bottom: 16px">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span>患者信息</span>
              <el-button size="small" @click="openHistory">历史病历</el-button>
            </div>
          </template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="患者姓名">{{ record.patientName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="医生">{{ record.doctorName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ record.createdAt || '—' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <el-card shadow="hover" class="dashboard-card">
          <template #header><span>病历信息</span></template>
          <el-form :model="record" label-width="100px">
            <el-form-item label="主诉">
              <el-input v-model="record.chiefComplaint" type="textarea" :rows="2" placeholder="请输入主诉" />
            </el-form-item>
            <el-form-item label="现病史">
              <el-input v-model="record.presentIllness" type="textarea" :rows="3" placeholder="请输入现病史" />
            </el-form-item>
            <el-form-item label="既往史">
              <el-input v-model="record.pastHistory" type="textarea" :rows="2" placeholder="请输入既往史" />
            </el-form-item>
            <el-form-item label="诊断">
              <el-input v-model="record.diagnosis" type="textarea" :rows="2" placeholder="请输入诊断结果" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveRecord">保存</el-button>
              <el-button type="success" :loading="saving" @click="saveAndComplete">
                完成并结束问诊
              </el-button>
              <el-button @click="finishConsult" type="danger" :loading="finishing">结束问诊</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="10">
        <el-card shadow="hover" class="dashboard-card" style="margin-bottom: 16px">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span>处方</span>
              <el-button type="primary" size="small" @click="openAddPrescription">+ 添加药品</el-button>
            </div>
          </template>
          <el-table :data="prescriptions" stripe empty-text="暂无处方">
            <el-table-column prop="drugName" label="药品" width="100" />
            <el-table-column prop="dosage" label="剂量" width="60" />
            <el-table-column prop="frequency" label="频次" width="80" />
            <el-table-column prop="quantity" label="数量" width="60" />
            <el-table-column prop="totalAmount" label="金额" width="70" />
          </el-table>
        </el-card>

        <el-card shadow="hover" class="dashboard-card">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span>检查项目</span>
              <el-button type="primary" size="small" @click="openAddExam">+ 开具检查</el-button>
            </div>
          </template>
          <el-table :data="examOrders" stripe empty-text="暂无检查项目">
            <el-table-column prop="itemName" label="检查项目" width="120" />
            <el-table-column prop="status" label="状态" width="80">
              <template #default="{ row }">
                <el-tag :type="row.status === 'COMPLETED' ? 'success' : 'warning'" size="small">
                  {{ row.status === 'COMPLETED' ? '已完成' : '已开单' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="addPrescriptionDialog.visible" title="添加药品处方" width="500px">
      <el-form :model="addPrescriptionDialog.form" label-width="100px">
        <el-form-item label="选择药品" required>
          <el-select v-model="addPrescriptionDialog.form.drugId" placeholder="请选择药品" filterable style="width: 100%">
            <el-option v-for="d in drugOptions" :key="d.drugId" :label="`${d.drugName}（${d.specification}）`" :value="d.drugId" />
          </el-select>
        </el-form-item>
        <el-form-item label="剂量" required>
          <el-input v-model="addPrescriptionDialog.form.dosage" placeholder="如：10mg" />
        </el-form-item>
        <el-form-item label="频次" required>
          <el-input v-model="addPrescriptionDialog.form.frequency" placeholder="如：一天三次" />
        </el-form-item>
        <el-form-item label="用法">
          <el-input v-model="addPrescriptionDialog.form.usageInstruction" placeholder="如：饭后服用" />
        </el-form-item>
        <el-form-item label="天数" required>
          <el-input-number v-model="addPrescriptionDialog.form.daysSupply" :min="1" :max="90" style="width: 100%" />
        </el-form-item>
        <el-form-item label="数量" required>
          <el-input-number v-model="addPrescriptionDialog.form.quantity" :min="1" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addPrescriptionDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="addPrescriptionLoading" @click="confirmAddPrescription">确认添加</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="addExamDialog.visible" title="开具检查申请" width="500px">
      <el-form :model="addExamDialog.form" label-width="100px">
        <el-form-item label="选择项目" required>
          <el-select v-model="addExamDialog.form.examItemId" placeholder="请选择检查项目" filterable style="width: 100%">
            <el-option v-for="e in examItemOptions" :key="e.examItemId" :label="`${e.examName}（${e.bodyPart}）`" :value="e.examItemId" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="addExamDialog.form.examNotes" type="textarea" :rows="2" placeholder="检查备注" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addExamDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="addExamLoading" @click="confirmAddExam">确认开具</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="historyDialog.visible" title="历史病历" width="800px">
      <el-table :data="historyList" stripe v-loading="historyLoading" empty-text="暂无历史病历">
        <el-table-column prop="createdAt" label="就诊时间" width="160" />
        <el-table-column prop="chiefComplaint" label="主诉" min-width="200" show-overflow-tooltip />
        <el-table-column prop="diagnosis" label="诊断" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="viewHistoryDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="detailDialog.visible" title="病历详情" width="600px">
      <el-descriptions :column="2" border v-if="detailRecord">
        <el-descriptions-item label="就诊时间">{{ detailRecord.createdAt }}</el-descriptions-item>
        <el-descriptions-item label="诊断">{{ detailRecord.diagnosis }}</el-descriptions-item>
        <el-descriptions-item label="主诉" :span="2">{{ detailRecord.chiefComplaint }}</el-descriptions-item>
        <el-descriptions-item label="现病史" :span="2">{{ detailRecord.presentIllness }}</el-descriptions-item>
        <el-descriptions-item label="既往史" :span="2">{{ detailRecord.pastHistory }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailDialog.visible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getRecordByAppointment, createMedicalRecord, updateMedicalRecord, addPrescription, addExamOrder, getDrugStocks, getExamItems, getPrescriptions, getExamOrders, getPatientRecords } from '../../api/clinical'
import { finishConsultation } from '../../api/appointment'
import type { MedicalRecord, Prescription, ExamOrder, DrugItem, ExamItem } from '../../types'

const route = useRoute()
const router = useRouter()
const saving = ref(false)
const finishing = ref(false)
const addPrescriptionLoading = ref(false)
const addExamLoading = ref(false)
const drugOptions = ref<DrugItem[]>([])
const examItemOptions = ref<ExamItem[]>([])

const record = reactive<MedicalRecord>({
  recordId: '', appointmentId: '', patientId: '', patientName: '',
  doctorId: '', doctorName: '', chiefComplaint: '', presentIllness: '',
  pastHistory: '', diagnosis: '', aiSuggestion: {}, status: 'DRAFT',
  prescriptions: [], examOrders: []
})

const prescriptions = ref<Prescription[]>([])
const examOrders = ref<ExamOrder[]>([])

const addPrescriptionDialog = reactive({
  visible: false,
  form: { recordId: '', drugId: '', dosage: '', frequency: '', usageInstruction: '', daysSupply: 7, quantity: 1 }
})

const addExamDialog = reactive({
  visible: false,
  form: { recordId: '', examItemId: '', examNotes: '' }
})

const historyDialog = reactive({ visible: false })
const detailDialog = reactive({ visible: false })
const historyLoading = ref(false)
const historyList = ref<MedicalRecord[]>([])
const detailRecord = ref<MedicalRecord | null>(null)

async function loadRecord() {
  const appointmentId = route.params.appointmentId as string
  if (!appointmentId) return
  record.appointmentId = appointmentId
  const qPatientName = route.query.patientName as string
  const qPatientId = route.query.patientId as string
  if (qPatientName) record.patientName = qPatientName
  if (qPatientId) record.patientId = qPatientId
  try {
    const info = JSON.parse(localStorage.getItem('userInfo') || '{}')
    if (info.realName) record.doctorName = info.realName
    if (info.userId || info.doctorId) record.doctorId = info.userId || info.doctorId
  } catch {}
  // 先查已有病历，不存在再创建
  try {
    const res = await getRecordByAppointment(appointmentId)
    if (res.data?.recordId) {
      record.recordId = res.data.recordId
      return
    }
  } catch {}
  // 没有已有病历 → 创建草稿
  try {
    const payload: any = {
      appointmentId, patientName: record.patientName, patientId: record.patientId,
      doctorName: record.doctorName, doctorId: record.doctorId,
      chiefComplaint: '', presentIllness: '', pastHistory: '', diagnosis: '',
      aisuggestion: '', aiSuggestion: '', status: 'DRAFT'
    }
    const res = await createMedicalRecord(payload)
    if (res.data?.recordId) record.recordId = res.data.recordId
  } catch (err) { console.error(err) }
}

async function ensureRecord(): Promise<boolean> {
  if (record.recordId) return true
  try {
    const payload: any = {
      appointmentId: record.appointmentId, patientName: record.patientName, patientId: record.patientId,
      doctorName: record.doctorName, doctorId: record.doctorId,
      chiefComplaint: '', presentIllness: '', pastHistory: '', diagnosis: '',
      aisuggestion: '', aiSuggestion: '', status: 'DRAFT'
    }
    const res = await createMedicalRecord(payload)
    if (res.data?.recordId) { record.recordId = res.data.recordId; return true }
  } catch { /* 已存在 */ }
  return false
}

async function openHistory() {
  const patientId = record.patientId
  if (!patientId) { ElMessage.warning('无法获取患者ID'); return }
  historyLoading.value = true
  historyDialog.visible = true
  try {
    const res = await getPatientRecords(patientId, 0, 20)
    const records = res.data
    historyList.value = Array.isArray(records) ? records : records?.content || []
  } catch { historyList.value = [] } finally { historyLoading.value = false }
}

function viewHistoryDetail(row: MedicalRecord) {
  detailRecord.value = row
  detailDialog.visible = true
}

function openAddPrescription() {
  addPrescriptionDialog.visible = true
  addPrescriptionDialog.form = { recordId: record.recordId, drugId: '', dosage: '', frequency: '', usageInstruction: '', daysSupply: 7, quantity: 1 }
  if (drugOptions.value.length === 0) {
    getDrugStocks().then(res => {
      const data = res?.data
      drugOptions.value = Array.isArray(data) ? data : data?.content || []
    }).catch(() => {})
  }
}

function openAddExam() {
  addExamDialog.visible = true
  addExamDialog.form = { recordId: record.recordId, examItemId: '', examNotes: '' }
  if (examItemOptions.value.length === 0) {
    getExamItems().then(res => { examItemOptions.value = res?.data || [] }).catch(() => {})
  }
}

async function saveRecord() {
  if (!record.recordId) { ElMessage.warning('病历尚未创建'); return }
  saving.value = true
  try {
    await updateMedicalRecord({
      appointmentId: record.appointmentId,
      chiefComplaint: record.chiefComplaint,
      presentIllness: record.presentIllness,
      pastHistory: record.pastHistory,
      diagnosis: record.diagnosis,
      aiSuggestion: null,
      status: 'DRAFT'
    })
    ElMessage.success('已保存')
  } catch (err) { console.error(err) } finally { saving.value = false }
}

async function saveAndComplete() {
  if (!record.recordId) { ElMessage.warning('病历尚未创建'); return }
  saving.value = true
  try {
    await updateMedicalRecord({
      appointmentId: record.appointmentId,
      chiefComplaint: record.chiefComplaint,
      presentIllness: record.presentIllness,
      pastHistory: record.pastHistory,
      diagnosis: record.diagnosis,
      aiSuggestion: null,
      status: 'COMPLETED'
    })
    await finishConsultation(record.appointmentId)
    ElMessage.success('问诊完成')
    router.push('/doctor/dashboard')
  } catch (err) { console.error(err) } finally { saving.value = false }
}

async function finishConsult() {
  finishing.value = true
  try {
    await finishConsultation(record.appointmentId)
    ElMessage.success('问诊结束')
    router.push('/doctor/dashboard')
  } catch (err) { console.error(err) } finally { finishing.value = false }
}

async function confirmAddPrescription() {
  if (!record.recordId) { ElMessage.warning('病历尚未创建'); return }
  addPrescriptionLoading.value = true
  try {
    addPrescriptionDialog.form.recordId = record.recordId
    await addPrescription(addPrescriptionDialog.form)
    ElMessage.success('处方已添加')
    addPrescriptionDialog.visible = false
    const res = await getPrescriptions(record.recordId)
    const data = res.data
    prescriptions.value = Array.isArray(data) ? data : []
  } catch (err) { console.error(err) } finally { addPrescriptionLoading.value = false }
}

async function confirmAddExam() {
  if (!record.recordId) { ElMessage.warning('病历尚未创建'); return }
  addExamLoading.value = true
  try {
    addExamDialog.form.recordId = record.recordId
    await addExamOrder(addExamDialog.form)
    ElMessage.success('检查申请已开具')
    addExamDialog.visible = false
    const res = await getExamOrders(record.recordId)
    const data = res.data
    examOrders.value = Array.isArray(data) ? data : data?.content || []
  } catch (err) { console.error(err) } finally { addExamLoading.value = false }
}

onMounted(loadRecord)
</script>

<style scoped>
.consultation { max-width: 1400px; }
</style>
