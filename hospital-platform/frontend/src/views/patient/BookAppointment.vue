<template>
  <div class="book-appointment">
    <h2 class="page-title">预约挂号</h2>

    <div class="booking-layout">
      <section class="booking-main">
        <el-card shadow="hover" class="dashboard-card">
          <template #header>
            <span>选择科室与医生</span>
          </template>
          <el-form :model="queryForm" label-position="top">
            <el-row :gutter="20">
              <el-col :xs="24" :sm="12" :md="6">
                <el-form-item label="科室">
                  <el-tree-select
                    v-model="queryForm.deptId"
                    :data="deptTree"
                    :props="{ label: 'deptName', value: 'deptId', children: 'children' }"
                    placeholder="请选择科室"
                    check-strictly
                    filterable
                    clearable
                    style="width: 100%"
                    @change="handleDeptChange"
                  />
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12" :md="6">
                <el-form-item label="号别">
                  <el-select
                    v-model="queryForm.registLevelId"
                    placeholder="不限号别"
                    clearable
                    style="width: 100%"
                    @change="handleFilterChange"
                  >
                    <el-option
                      v-for="level in registLevelList"
                      :key="level.id"
                      :value="Number(level.id)"
                      :label="`${level.registName} (¥${Number(level.registFee).toFixed(2)})`"
                    />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12" :md="6">
                <el-form-item label="医生">
                  <el-select v-model="queryForm.doctorId" placeholder="请选择医生" clearable filterable style="width: 100%" @change="handleFilterChange">
                    <el-option
                      v-for="doc in filteredDoctors"
                      :key="doc.doctorId"
                      :label="`${doc.doctorName} (${doc.title || '医师'})`"
                      :value="doc.doctorId"
                    />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12" :md="6">
                <el-form-item label="日期">
                  <el-date-picker
                    v-model="queryForm.workDate"
                    type="date"
                    placeholder="选择日期"
                    value-format="YYYY-MM-DD"
                    style="width: 100%"
                    @change="handleFilterChange"
                  />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </el-card>

        <el-card shadow="hover" class="dashboard-card schedule-card">
          <template #header>
            <span>可预约排班</span>
          </template>
          <div v-if="aiRecommendedSchedule" class="ai-recommend-card">
            <div class="ai-recommend-main">
              <div class="ai-recommend-title">
                <el-tag type="success" size="small">AI 推荐</el-tag>
                <span>{{ aiRecommendedSchedule.workDate }} {{ aiRecommendedSchedule.timeSlotDesc }}</span>
              </div>
              <div class="ai-recommend-meta">
                {{ aiRecommendedSchedule.deptName }} · {{ aiRecommendedSchedule.doctorName }} ·
                {{ aiRecommendedSchedule.doctorTitle || '医师' }} · {{ aiRecommendedSchedule.registName }} ·
                剩余 {{ aiRecommendedSchedule.remainQuota }} 号 · ¥{{ aiRecommendedSchedule.registFee?.toFixed(2) }}
              </div>
            </div>
            <el-button
              type="primary"
              size="small"
              :disabled="bookingLoading || aiRecommendedSchedule.remainQuota <= 0"
              @click="handleBook(aiRecommendedSchedule)"
            >
              挂号
            </el-button>
          </div>
          <el-table
            :data="filteredSchedules"
            stripe
            v-loading="loading"
            empty-text="当前筛选条件下暂无可预约排班"
            :row-class-name="scheduleRowClassName"
            :default-sort="defaultSort"
            @sort-change="handleSortChange"
          >
            <el-table-column prop="workDate" label="日期" width="96" sortable="custom" />
            <el-table-column prop="timeSlotDesc" label="时段" width="64" />
            <el-table-column label="医生" width="120">
              <template #default="{ row }">
                <div class="doctor-cell">
                  <span class="doctor-name">{{ row.doctorName }}</span>
                  <span class="doctor-title">{{ row.doctorTitle }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="deptName" label="科室" min-width="84" />
            <el-table-column prop="registName" label="号别" min-width="104" sortable="custom">
              <template #default="{ row }">
                <div class="regist-cell">
                  <el-tag :type="row.registName === '普通号' ? 'info' : 'warning'" size="small">
                    {{ row.registName }}
                  </el-tag>
                  <el-tag v-if="String(row.scheduleId) === aiRecommendedScheduleId" type="success" size="small">AI 推荐</el-tag>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="registFee" label="费用" width="76" sortable="custom">
              <template #default="{ row }">
                <span class="fee-text">¥{{ row.registFee?.toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="remainQuota" label="余号" min-width="76" sortable="custom">
              <template #default="{ row }">
                <el-tag :type="row.remainQuota > 5 ? 'success' : row.remainQuota > 0 ? 'warning' : 'danger'" size="small">
                  {{ row.remainQuota }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="84" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" size="small" :disabled="bookingLoading || row.remainQuota <= 0" @click="handleBook(row)">
                  挂号
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div v-if="pagination.total > 0" class="pagination-wrapper">
            <el-pagination
              v-model:current-page="pagination.page"
              v-model:page-size="pagination.size"
              :page-sizes="[10, 20, 30, 50, 100]"
              :total="pagination.total"
              :pager-count="5"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="handleSizeChange"
              @current-change="handleCurrentChange"
            />
          </div>
        </el-card>
      </section>

      <aside class="booking-side">
        <TriageAssistantPanel
          embedded
          :departments="triageDepartments"
          :schedules="scheduleList"
          @preselect-department="applyTriageDepartment"
          @recommend-schedule="applyAiRecommendedSchedule"
        />
      </aside>
    </div>

    <el-dialog v-model="bookDialog.visible" title="确认挂号" width="500px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="医生">{{ bookDialog.item?.doctorName }}</el-descriptions-item>
        <el-descriptions-item label="职称">{{ bookDialog.item?.doctorTitle }}</el-descriptions-item>
        <el-descriptions-item label="科室">{{ bookDialog.item?.deptName }}</el-descriptions-item>
        <el-descriptions-item label="号别">
          <el-tag :type="bookDialog.item?.registName === '普通号' ? 'info' : 'warning'" size="small">
            {{ bookDialog.item?.registName }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="日期">{{ bookDialog.item?.workDate }}</el-descriptions-item>
        <el-descriptions-item label="时段">{{ bookDialog.item?.timeSlotDesc }}</el-descriptions-item>
        <el-descriptions-item label="挂号费用">
          <span class="fee-highlight">¥{{ bookDialog.item?.registFee?.toFixed(2) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="剩余号源">{{ bookDialog.item?.remainQuota }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="bookDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="openPaymentDialog">确认挂号</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="paymentDialog.visible" title="挂号收费" width="420px" align-center>
      <div class="payment-dialog">
        <img class="payment-image" :src="mockPaymentImage" alt="模拟挂号收费二维码" />
        <div class="payment-info">
          <div class="payment-title">请确认挂号费用</div>
          <div class="payment-amount">¥{{ paymentAmount }}</div>
        </div>
      </div>
      <template #footer>
        <el-button :disabled="bookingLoading" @click="paymentDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="bookingLoading" @click="confirmBook">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { bookAppointment, getBookingList, getRegistLevelList } from '../../api/appointment'
import type { RegistLevel, Schedule } from '../../types'
import TriageAssistantPanel from './TriageAssistantPanel.vue'
import mockPaymentImage from '../../assets/mock-registration-payment.svg'

const route = useRoute()
const loading = ref(false)
const bookingLoading = ref(false)
const scheduleList = ref<Schedule[]>([])
const registLevelList = ref<RegistLevel[]>([])
const aiRecommendedSchedule = ref<Schedule | null>(null)
const doctorList = ref<any[]>([])
const deptTree = ref<any[]>([])
const aiRecommendedScheduleId = ref('')
let scheduleRequestSeq = 0

const queryForm = reactive({
  deptId: undefined as string | undefined,
  registLevelId: undefined as number | undefined,
  doctorId: undefined as string | undefined,
  workDate: undefined as string | undefined
})

const pagination = reactive({
  page: 1,
  size: 20,
  total: 0,
  totalPages: 0
})

const sortState = reactive({
  sortBy: 'date' as 'date' | 'fee' | 'level' | 'remainingQuota',
  sortOrder: 'asc' as 'asc' | 'desc'
})

const defaultSort = {
  prop: 'workDate',
  order: 'ascending'
} as const

const bookDialog = reactive({
  visible: false,
  item: null as Schedule | null
})

const paymentDialog = reactive({
  visible: false
})

const paymentAmount = computed(() => {
  return Number(bookDialog.item?.registFee || 0).toFixed(2)
})

const triageDepartments = computed(() =>
  deptTree.value.map((item) => ({
    deptId: String(item.deptId),
    deptName: item.deptName,
    description: item.description || ''
  }))
)

const filteredDoctors = computed(() => {
  return doctorList.value.filter((doctor) => {
    if (!queryForm.deptId) {
      return true
    }
    return String(doctor.deptId) === String(queryForm.deptId)
  })
})

const filteredSchedules = computed(() => {
  return scheduleList.value.filter((item) => {
    if (queryForm.deptId && String(item.deptId) !== String(queryForm.deptId)) {
      return false
    }

    if (queryForm.registLevelId && Number(item.registLevelId) !== Number(queryForm.registLevelId)) {
      return false
    }

    if (queryForm.doctorId && String(item.doctorId) !== String(queryForm.doctorId)) {
      return false
    }

    if (queryForm.workDate && item.workDate !== queryForm.workDate) {
      return false
    }

    return true
  })
})

function getUserIdFromToken(): string {
  try {
    const info = JSON.parse(localStorage.getItem('userInfo') || '{}')
    return String(info.userId || '')
  } catch {
    return ''
  }
}

function handleDeptChange() {
  if (queryForm.doctorId && !filteredDoctors.value.find((item) => String(item.doctorId) === String(queryForm.doctorId))) {
    queryForm.doctorId = undefined
  }
  handleFilterChange()
}

function handleFilterChange() {
  pagination.page = 1
  loadSchedules()
}

function applyTriageDepartment(payload: { departmentId: string; departmentName: string }) {
  const matched = resolveDepartmentSelection(payload)
  if (!matched) {
    ElMessage.warning('当前推荐科室暂未映射到可预约科室，请手动选择')
    return
  }
  queryForm.deptId = matched.deptId
  queryForm.doctorId = undefined
  handleDeptChange()
  ElMessage.success(`已为您预选科室：${matched.deptName}`)
}

function applyAiRecommendedSchedule(payload: { scheduleId: string; departmentId?: string; suggestedDate?: string; schedule?: Schedule }) {
  aiRecommendedScheduleId.value = payload.scheduleId || ''
  aiRecommendedSchedule.value = payload.schedule || null
  if (payload.departmentId) {
    queryForm.deptId = String(payload.departmentId)
    queryForm.doctorId = undefined
  }
  if (payload.suggestedDate) {
    queryForm.workDate = payload.suggestedDate
  }
  if (payload.departmentId || payload.suggestedDate) {
    pagination.page = 1
    loadSchedules()
  }
}

function resolveDepartmentSelection(payload: { departmentId: string; departmentName: string }) {
  const departments = triageDepartments.value

  if (payload.departmentId) {
    const byId = departments.find((item) => String(item.deptId) === String(payload.departmentId))
    if (byId) {
      return byId
    }
  }

  const normalizedTarget = normalizeDepartmentName(payload.departmentName)
  if (!normalizedTarget) {
    return null
  }

  const exactMatch = departments.find((item) => normalizeDepartmentName(item.deptName) === normalizedTarget)
  if (exactMatch) {
    return exactMatch
  }

  let bestMatch: { deptId: string; deptName: string; description?: string } | null = null
  let bestLength = -1
  departments.forEach((item) => {
    const candidate = normalizeDepartmentName(item.deptName)
    if (!candidate) {
      return
    }
    if ((candidate.includes(normalizedTarget) || normalizedTarget.includes(candidate)) && candidate.length > bestLength) {
      bestMatch = item
      bestLength = candidate.length
    }
  })
  return bestMatch
}

function normalizeDepartmentName(value?: string) {
  return String(value || '').trim().replace(/\s+/g, '').toLowerCase()
}

async function loadSchedules() {
  const requestSeq = ++scheduleRequestSeq
  loading.value = true
  try {
    const res = await getBookingList({
      page: pagination.page,
      size: pagination.size,
      departmentId: queryForm.deptId,
      doctorId: queryForm.doctorId,
      scheduleDate: queryForm.workDate,
      sortBy: sortState.sortBy,
      sortOrder: sortState.sortOrder
    })
    if (requestSeq !== scheduleRequestSeq) {
      return
    }
    const pageData = res.data || {}
    const pageResult = pageData as any
    const list = Array.isArray(pageResult) ? pageResult : pageResult.content || []
    scheduleList.value = list
    pagination.total = Number(pageResult.total || list.length || 0)
    pagination.page = Number(pageResult.page || pagination.page || 1)
    pagination.size = Number(pageResult.size || pagination.size || 20)
    pagination.totalPages = Number(pageResult.totalPages || Math.ceil(pagination.total / pagination.size) || 0)
    deptTree.value = pageResult.departments || buildDepartmentsFromSchedules(list)
    doctorList.value = pageResult.doctors || buildDoctorsFromSchedules(list)
    refreshRecommendedScheduleFromPage(list)
    if (pagination.total > 0 && pagination.page > pagination.totalPages) {
      pagination.page = Math.max(1, pagination.totalPages)
      await loadSchedules()
    }
  } catch (err) {
    console.error(err)
    if (requestSeq === scheduleRequestSeq) {
      scheduleList.value = []
      pagination.total = 0
      pagination.totalPages = 0
      ElMessage.error('排班加载失败，请稍后重试')
    }
  } finally {
    if (requestSeq === scheduleRequestSeq) {
      loading.value = false
    }
  }
}

async function loadRegistLevels() {
  try {
    const res = await getRegistLevelList()
    registLevelList.value = Array.isArray(res.data) ? res.data : []
  } catch (error) {
    console.error(error)
    ElMessage.error('加载号别列表失败')
  }
}

function refreshRecommendedScheduleFromPage(list: Schedule[]) {
  if (!aiRecommendedScheduleId.value) {
    aiRecommendedSchedule.value = null
    return
  }
  const matched = list.find((item) => String(item.scheduleId) === aiRecommendedScheduleId.value)
  if (matched) {
    aiRecommendedSchedule.value = matched
  }
}

function buildDepartmentsFromSchedules(list: Schedule[]) {
  const deptMap = new Map<string, any>()
  list.forEach((s: Schedule) => {
    if (!deptMap.has(String(s.deptId))) {
      deptMap.set(String(s.deptId), {
        deptId: String(s.deptId),
        deptName: s.deptName,
        children: []
      })
    }
  })
  return Array.from(deptMap.values())
}

function buildDoctorsFromSchedules(list: Schedule[]) {
  const docs: any[] = []
  list.forEach((s: Schedule) => {
    if (s.doctorId && !docs.find((d: any) => String(d.doctorId) === String(s.doctorId))) {
      docs.push({ doctorId: String(s.doctorId), doctorName: s.doctorName, title: s.doctorTitle, deptId: String(s.deptId) })
    }
  })
  return docs
}

function handleSizeChange(size: number) {
  pagination.size = size
  pagination.page = 1
  loadSchedules()
}

function handleCurrentChange(page: number) {
  pagination.page = page
  loadSchedules()
}

function handleSortChange({ prop, order }: { prop: string; order: 'ascending' | 'descending' | null }) {
  const mapped = mapSortProp(prop)
  sortState.sortBy = mapped || 'date'
  sortState.sortOrder = order === 'descending' ? 'desc' : 'asc'
  pagination.page = 1
  loadSchedules()
}

function mapSortProp(prop?: string): 'date' | 'fee' | 'level' | 'remainingQuota' | '' {
  if (prop === 'workDate') return 'date'
  if (prop === 'registFee') return 'fee'
  if (prop === 'registName') return 'level'
  if (prop === 'remainQuota') return 'remainingQuota'
  return ''
}

function handleBook(row: Schedule) {
  bookDialog.item = row
  bookDialog.visible = true
}

function openPaymentDialog() {
  if (!bookDialog.item) return
  bookDialog.visible = false
  paymentDialog.visible = true
}

function scheduleRowClassName({ row }: { row: Schedule }) {
  return String(row.scheduleId) === aiRecommendedScheduleId.value ? 'ai-recommended-row' : ''
}

async function confirmBook() {
  if (!bookDialog.item) return
  const patientId = getUserIdFromToken()
  if (!patientId) {
    ElMessage.warning('未获取到用户信息，请重新登录')
    return
  }

  bookingLoading.value = true
  try {
    await bookAppointment({
      scheduleId: bookDialog.item.scheduleId,
      patientId,
      registLevelId: Number(bookDialog.item.registLevelId)
    })
    ElMessage.success('挂号成功！')
    paymentDialog.visible = false
    await loadSchedules()
  } catch (err) {
    console.error(err)
  } finally {
    bookingLoading.value = false
  }
}

onMounted(async () => {
  await Promise.all([
    loadSchedules(),
    loadRegistLevels()
  ])
  const deptId = route.query.deptId as string | undefined
  if (deptId) {
    queryForm.deptId = deptId
    pagination.page = 1
    await loadSchedules()
  }
})
</script>

<style scoped>
.book-appointment {
  min-width: 0;
}

.booking-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 20px;
  align-items: start;
}

.booking-main {
  min-width: 0;
}

.schedule-card {
  margin-top: 16px;
}

.booking-side {
  min-width: 0;
  position: sticky;
  top: 8px;
  height: calc(100vh - 176px);
}

.booking-side :deep(.triage-panel) {
  height: 100%;
}

.doctor-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  line-height: 1.35;
}

.doctor-name {
  font-weight: 600;
  color: var(--ink-800);
}

.doctor-title {
  font-size: 12px;
  color: var(--ink-500);
}

.fee-text {
  color: #f56c6c;
  font-weight: 600;
}

.fee-highlight {
  color: #f56c6c;
  font-size: 18px;
  font-weight: 700;
}

.payment-dialog {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
}

.payment-image {
  width: min(260px, 100%);
  aspect-ratio: 1;
  object-fit: contain;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #f8fafc;
}

.payment-info {
  width: 100%;
  text-align: center;
}

.payment-title {
  color: #606266;
  line-height: 1.5;
}

.payment-amount {
  margin-top: 6px;
  color: #f56c6c;
  font-size: 24px;
  font-weight: 700;
}

.regist-cell {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.ai-recommend-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
  padding: 12px 14px;
  border: 1px solid #b7ebc6;
  border-radius: 8px;
  background: #f0fdf4;
}

.ai-recommend-main {
  min-width: 0;
}

.ai-recommend-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-weight: 700;
  color: #1f2937;
}

.ai-recommend-meta {
  margin-top: 6px;
  color: #4b5563;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
  overflow-x: auto;
}

.pagination-wrapper :deep(.el-pagination) {
  flex-wrap: wrap;
  row-gap: 8px;
  justify-content: flex-end;
}

:deep(.ai-recommended-row) {
  --el-table-tr-bg-color: #f0fdf4;
}

@media (max-width: 1400px) {
  .booking-layout {
    grid-template-columns: minmax(0, 1fr) 320px;
  }
}

@media (max-width: 1180px) {
  .booking-layout {
    grid-template-columns: 1fr;
  }

  .booking-side {
    position: static;
    height: auto;
  }

  .booking-side :deep(.triage-panel) {
    min-height: 560px;
  }

  .ai-recommend-card {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
